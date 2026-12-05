package com.kuafi.callrecording.api

import android.app.role.RoleManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

/**
 * Snapshot of documented Android OS, hardware, and permission properties used for compatibility checks.
 */
data class DeviceEnvironmentSnapshot(
    val manufacturer: String,
    val brand: String,
    val model: String,
    val androidVersion: String,
    val apiLevel: Int,
    val hasTelephonyFeature: Boolean,
    val hasMicrophoneFeature: Boolean,
    val isSystemApp: Boolean,
    val hasCaptureAudioOutputPermission: Boolean,
    val defaultDialerPackage: String?,
    val isCurrentAppDefaultDialer: Boolean
)

/**
 * Abstraction for inspecting documented Android environment properties without UI dependencies.
 */
fun interface DeviceEnvironmentInspector {
    fun inspect(context: Context): DeviceEnvironmentSnapshot
}

class AndroidDeviceEnvironmentInspector : DeviceEnvironmentInspector {
    override fun inspect(context: Context): DeviceEnvironmentSnapshot {
        val pm = context.packageManager
        val hasTelephony = pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        val hasMic = pm.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)

        val flags = context.applicationInfo.flags
        val isSystemApp = (flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
            (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

        val hasCaptureAudioOutput = ContextCompat.checkSelfPermission(
            context,
            "android.permission.CAPTURE_AUDIO_OUTPUT"
        ) == PackageManager.PERMISSION_GRANTED

        val defaultDialerPackage = try {
            val telecomManager = context.getSystemService(TelecomManager::class.java)
            telecomManager?.defaultDialerPackage
        } catch (_: Exception) {
            null
        }

        val isDefaultDialer = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
            } else {
                defaultDialerPackage == context.packageName
            }
        } catch (_: Exception) {
            false
        }

        return DeviceEnvironmentSnapshot(
            manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Unknown" },
            brand = Build.BRAND.orEmpty().ifBlank { "Unknown" },
            model = Build.MODEL.orEmpty().ifBlank { "Unknown" },
            androidVersion = Build.VERSION.RELEASE.orEmpty().ifBlank { "Unknown" },
            apiLevel = Build.VERSION.SDK_INT,
            hasTelephonyFeature = hasTelephony,
            hasMicrophoneFeature = hasMic,
            isSystemApp = isSystemApp,
            hasCaptureAudioOutputPermission = hasCaptureAudioOutput,
            defaultDialerPackage = defaultDialerPackage,
            isCurrentAppDefaultDialer = isDefaultDialer
        )
    }
}
