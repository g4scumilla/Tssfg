package com.example.model

import android.telecom.PhoneAccountHandle

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class MainTab(val title: String) {
    RECENTS("Recents"),
    CONTACTS("Contacts"),
    KEYPAD("Keypad"),
    FAVOURITES("Favourites")
}

enum class RecentFilter(val label: String) {
    ALL("All"),
    MISSED("Missed"),
    INCOMING("Incoming"),
    OUTGOING("Outgoing")
}

enum class CallDirection {
    INCOMING,
    OUTGOING,
    MISSED,
    REJECTED,
    VOICEMAIL,
    BLOCKED,
    UNKNOWN
}

data class SimAccount(
    val id: String,
    val label: String,
    val carrierName: String,
    val slotIndex: Int,
    val phoneNumber: String? = null,
    val accountHandle: PhoneAccountHandle? = null
)

data class ContactPhone(
    val number: String,
    val normalizedNumber: String,
    val label: String
)

data class ContactEntry(
    val id: Long,
    val lookupKey: String,
    val displayName: String,
    val primaryNumber: String,
    val phones: List<ContactPhone>,
    val isStarred: Boolean,
    val photoUri: String? = null
)

data class RecentCallEntry(
    val id: Long,
    val number: String,
    val formattedNumber: String,
    val cachedName: String?,
    val direction: CallDirection,
    val timestampMillis: Long,
    val durationSeconds: Long,
    val simLabel: String? = null,
    val phoneAccountId: String? = null
)

data class PermissionStatus(
    val callPhone: Boolean = false,
    val readContacts: Boolean = false,
    val writeContacts: Boolean = false,
    val readCallLog: Boolean = false,
    val readPhoneState: Boolean = false,
    val answerPhoneCalls: Boolean = false,
    val postNotifications: Boolean = false
) {
    val allCoreGranted: Boolean
        get() = callPhone && readContacts && readCallLog && readPhoneState
}

sealed interface CallPlacementResult {
    data object Placed : CallPlacementResult
    data class RequiresSimSelection(val number: String, val sims: List<SimAccount>) : CallPlacementResult
    data class OpenedSystemDialer(val reason: String) : CallPlacementResult
    data class Failed(val message: String) : CallPlacementResult
}
