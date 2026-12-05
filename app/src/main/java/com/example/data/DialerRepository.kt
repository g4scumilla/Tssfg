package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.CallLog
import android.provider.ContactsContract
import android.telecom.PhoneAccount
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.example.model.CallDirection
import com.example.model.ContactEntry
import com.example.model.ContactPhone
import com.example.model.PermissionStatus
import com.example.model.RecentCallEntry
import com.example.model.SimAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DialerRepository(private val context: Context) {

    fun checkPermissions(): PermissionStatus {
        fun granted(permission: String): Boolean =
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

        val answerGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            granted(Manifest.permission.ANSWER_PHONE_CALLS)
        } else {
            true
        }
        val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            granted(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }

        return PermissionStatus(
            callPhone = granted(Manifest.permission.CALL_PHONE),
            readContacts = granted(Manifest.permission.READ_CONTACTS),
            writeContacts = granted(Manifest.permission.WRITE_CONTACTS),
            readCallLog = granted(Manifest.permission.READ_CALL_LOG),
            readPhoneState = granted(Manifest.permission.READ_PHONE_STATE),
            answerPhoneCalls = answerGranted,
            postNotifications = notificationsGranted
        )
    }

    fun isDefaultDialer(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
            } else {
                val telecomManager = context.getSystemService(TelecomManager::class.java)
                telecomManager?.defaultDialerPackage == context.packageName
            }
        } catch (_: Exception) {
            false
        }
    }

    fun createDefaultDialerRequestIntent(): Intent? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
                } else {
                    null
                }
            } else {
                @Suppress("DEPRECATION")
                Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                    putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun loadSimAccounts(): List<SimAccount> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext emptyList()
        }

        val result = mutableListOf<SimAccount>()
        try {
            val telecomManager = context.getSystemService(TelecomManager::class.java)
            val subscriptionManager = context.getSystemService(SubscriptionManager::class.java)
            val subscriptions = subscriptionManager?.activeSubscriptionInfoList.orEmpty()
            val accounts = telecomManager?.callCapablePhoneAccounts.orEmpty()

            accounts.forEachIndexed { index, handle ->
                val phoneAccount: PhoneAccount? = telecomManager?.getPhoneAccount(handle)
                val matchedSub = subscriptions.firstOrNull { sub ->
                    handle.id.contains(sub.subscriptionId.toString()) ||
                        (sub.iccId != null && handle.id.contains(sub.iccId))
                } ?: subscriptions.getOrNull(index)

                val slotIndex = (matchedSub?.simSlotIndex ?: index) + 1
                val carrier = matchedSub?.carrierName?.toString()?.takeIf { it.isNotBlank() }
                    ?: phoneAccount?.label?.toString()?.takeIf { it.isNotBlank() }
                    ?: "SIM $slotIndex"
                val label = "SIM $slotIndex"
                val phoneNumber = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && matchedSub != null) {
                    try {
                        subscriptionManager?.getPhoneNumber(matchedSub.subscriptionId)?.takeIf { it.isNotBlank() }
                    } catch (_: SecurityException) {
                        null
                    }
                } else {
                    @Suppress("DEPRECATION")
                    matchedSub?.number?.takeIf { it.isNotBlank() }
                }

                result.add(
                    SimAccount(
                        id = handle.id,
                        label = label,
                        carrierName = carrier,
                        slotIndex = slotIndex,
                        phoneNumber = phoneNumber,
                        accountHandle = handle
                    )
                )
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: Exception) {
            return@withContext emptyList()
        }
        result
    }

    suspend fun loadContacts(): List<ContactEntry> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext emptyList()
        }

        val grouped = linkedMapOf<Long, MutableContactBuilder>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.LABEL,
            ContactsContract.CommonDataKinds.Phone.STARRED,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
        )

        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val lookupIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val normIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER)
                val typeIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.TYPE)
                val labelIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LABEL)
                val starredIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.STARRED)
                val photoIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)

                while (cursor.moveToNext()) {
                    val contactId = cursor.getLong(idIdx)
                    val rawNumber = cursor.getString(numIdx)?.trim().orEmpty()
                    if (rawNumber.isEmpty()) continue

                    val displayName = cursor.getString(nameIdx)?.trim().takeIf { !it.isNullOrEmpty() } ?: rawNumber
                    val lookupKey = cursor.getString(lookupIdx).orEmpty()
                    val normalized = cursor.getString(normIdx)?.takeIf { it.isNotBlank() }
                        ?: PhoneNumberUtilsHelper.normalizeDigits(rawNumber)
                    val phoneType = cursor.getInt(typeIdx)
                    val customLabel = cursor.getString(labelIdx)
                    val typeLabel = ContactsContract.CommonDataKinds.Phone
                        .getTypeLabel(context.resources, phoneType, customLabel)
                        .toString()
                    val starred = cursor.getInt(starredIdx) == 1
                    val photoUri = cursor.getString(photoIdx)

                    val builder = grouped.getOrPut(contactId) {
                        MutableContactBuilder(
                            id = contactId,
                            lookupKey = lookupKey,
                            displayName = displayName,
                            isStarred = starred,
                            photoUri = photoUri
                        )
                    }
                    if (builder.phones.none { it.normalizedNumber == normalized && normalized.isNotEmpty() }) {
                        builder.phones.add(
                            ContactPhone(
                                number = rawNumber,
                                normalizedNumber = normalized,
                                label = typeLabel
                            )
                        )
                    }
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        }

        grouped.values.map { it.build() }
    }

    suspend fun toggleContactStarred(contactId: Long, starred: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext false
        }
        return@withContext try {
            val values = ContentValues().apply {
                put(ContactsContract.Contacts.STARRED, if (starred) 1 else 0)
            }
            val updated = context.contentResolver.update(
                ContactsContract.Contacts.CONTENT_URI,
                values,
                "${ContactsContract.Contacts._ID} = ?",
                arrayOf(contactId.toString())
            )
            updated > 0
        } catch (_: Exception) {
            false
        }
    }

    suspend fun loadRecentCalls(simAccounts: List<SimAccount>, limit: Int = 150): List<RecentCallEntry> =
        withContext(Dispatchers.IO) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG)
                != PackageManager.PERMISSION_GRANTED
            ) {
                return@withContext emptyList()
            }

            val simMap = simAccounts.associateBy { it.id }
            val recents = mutableListOf<RecentCallEntry>()
            val projection = arrayOf(
                CallLog.Calls._ID,
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
                CallLog.Calls.PHONE_ACCOUNT_ID
            )

            try {
                context.contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${CallLog.Calls.DATE} DESC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(CallLog.Calls._ID)
                    val numIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                    val nameIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
                    val typeIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.TYPE)
                    val dateIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DATE)
                    val durIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.DURATION)
                    val accountIdx = cursor.getColumnIndexOrThrow(CallLog.Calls.PHONE_ACCOUNT_ID)

                    while (cursor.moveToNext() && recents.size < limit) {
                        val number = cursor.getString(numIdx)?.trim().orEmpty()
                        val cachedName = cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotEmpty() }
                        val type = cursor.getInt(typeIdx)
                        val direction = when (type) {
                            CallLog.Calls.INCOMING_TYPE -> CallDirection.INCOMING
                            CallLog.Calls.OUTGOING_TYPE -> CallDirection.OUTGOING
                            CallLog.Calls.MISSED_TYPE -> CallDirection.MISSED
                            CallLog.Calls.REJECTED_TYPE -> CallDirection.REJECTED
                            CallLog.Calls.VOICEMAIL_TYPE -> CallDirection.VOICEMAIL
                            CallLog.Calls.BLOCKED_TYPE -> CallDirection.BLOCKED
                            else -> CallDirection.UNKNOWN
                        }
                        val accountId = cursor.getString(accountIdx)
                        val simLabel = accountId?.let { id ->
                            simMap[id]?.label ?: simMap.entries.firstOrNull { id.contains(it.key) }?.value?.label
                        }

                        recents.add(
                            RecentCallEntry(
                                id = cursor.getLong(idIdx),
                                number = number,
                                formattedNumber = if (number.isBlank()) "Private Number" else PhoneNumberUtilsHelper.formatForDisplay(number),
                                cachedName = cachedName,
                                direction = direction,
                                timestampMillis = cursor.getLong(dateIdx),
                                durationSeconds = cursor.getLong(durIdx),
                                simLabel = simLabel,
                                phoneAccountId = accountId
                            )
                        )
                    }
                }
            } catch (_: SecurityException) {
                return@withContext emptyList()
            }

            recents
        }

    suspend fun lookupCallerName(phoneNumber: String): String? = withContext(Dispatchers.IO) {
        if (phoneNumber.isBlank()) return@withContext null
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return@withContext null
        }

        return@withContext try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private class MutableContactBuilder(
        val id: Long,
        val lookupKey: String,
        val displayName: String,
        val isStarred: Boolean,
        val photoUri: String?
    ) {
        val phones = mutableListOf<ContactPhone>()
        fun build(): ContactEntry = ContactEntry(
            id = id,
            lookupKey = lookupKey,
            displayName = displayName,
            primaryNumber = phones.firstOrNull()?.number.orEmpty(),
            phones = phones.toList(),
            isStarred = isStarred,
            photoUri = photoUri
        )
    }
}
