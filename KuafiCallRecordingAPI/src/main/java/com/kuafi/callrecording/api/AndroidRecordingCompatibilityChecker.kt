package com.kuafi.callrecording.api

import android.content.Context
import android.os.Build

/**
 * Evaluates baseline Android OS and hardware compatibility for two-way SIM call recording
 * using documented Android platform APIs and permission checks.
 */
class AndroidRecordingCompatibilityChecker(
    private val environmentInspector: DeviceEnvironmentInspector = AndroidDeviceEnvironmentInspector()
) {

    fun check(
        context: Context,
        providerId: String = DEFAULT_PROVIDER_ID,
        providerName: String = DEFAULT_PROVIDER_NAME
    ): RecordingCapability {
        val env = environmentInspector.inspect(context)
        return evaluate(env, providerId, providerName)
    }

    internal fun evaluate(
        env: DeviceEnvironmentSnapshot,
        providerId: String = DEFAULT_PROVIDER_ID,
        providerName: String = DEFAULT_PROVIDER_NAME
    ): RecordingCapability {
        if (!env.hasTelephonyFeature || !env.hasMicrophoneFeature) {
            val missing = buildList {
                if (!env.hasTelephonyFeature) add("Device lacks PackageManager.FEATURE_TELEPHONY.")
                if (!env.hasMicrophoneFeature) add("Device lacks PackageManager.FEATURE_MICROPHONE.")
            }
            return RecordingCapability(
                state = RecordingState.NOT_SUPPORTED,
                isTelephonySupported = env.hasTelephonyFeature,
                isMicrophoneSupported = env.hasMicrophoneFeature,
                hasCaptureAudioOutputPermission = env.hasCaptureAudioOutputPermission,
                isSystemPrivilegedApp = env.isSystemApp,
                providerId = providerId,
                providerName = providerName,
                deviceManufacturer = env.manufacturer,
                deviceModel = env.model,
                androidVersion = env.androidVersion,
                apiLevel = env.apiLevel,
                defaultDialerPackage = env.defaultDialerPackage,
                summary = "Call recording is not supported because required telephony or microphone hardware is unavailable.",
                diagnosticDetails = missing
            )
        }

        val isTwoWayPermitted = env.hasCaptureAudioOutputPermission &&
            (env.isSystemApp || env.apiLevel < Build.VERSION_CODES.P)

        if (isTwoWayPermitted) {
            return RecordingCapability(
                state = RecordingState.AVAILABLE,
                isTelephonySupported = true,
                isMicrophoneSupported = true,
                hasCaptureAudioOutputPermission = true,
                isSystemPrivilegedApp = env.isSystemApp,
                providerId = providerId,
                providerName = providerName,
                deviceManufacturer = env.manufacturer,
                deviceModel = env.model,
                androidVersion = env.androidVersion,
                apiLevel = env.apiLevel,
                defaultDialerPackage = env.defaultDialerPackage,
                summary = "System-privileged CAPTURE_AUDIO_OUTPUT permission is granted and telephony hardware is present.",
                diagnosticDetails = listOf(
                    "CAPTURE_AUDIO_OUTPUT: Granted.",
                    "Telephony & Microphone features: Present."
                )
            )
        }

        val details = buildList {
            add(
                "CAPTURE_AUDIO_OUTPUT permission: " +
                    if (env.hasCaptureAudioOutputPermission) "Granted" else "Denied (signature|privileged system permission)."
            )
            add(
                "App privilege level: " +
                    if (env.isSystemApp) "System app" else "Third-party user-installed APK (cannot capture MediaRecorder.AudioSource.VOICE_CALL on Android ${env.androidVersion}, API ${env.apiLevel})."
            )
            add(
                "Default Dialer Role (RoleManager.ROLE_DIALER): " +
                    if (env.isCurrentAppDefaultDialer) {
                        "Held by this app, which enables InCallService UI but does not grant cellular audio capture."
                    } else {
                        "Held by ${env.defaultDialerPackage ?: "system default"}."
                    }
            )
            add("Microphone-only fallback is intentionally excluded because cellular HAL routes remote party audio away from standard third-party MIC capture.")
        }

        return RecordingCapability(
            state = RecordingState.UNAVAILABLE_OS_RESTRICTED,
            isTelephonySupported = true,
            isMicrophoneSupported = true,
            hasCaptureAudioOutputPermission = env.hasCaptureAudioOutputPermission,
            isSystemPrivilegedApp = env.isSystemApp,
            providerId = providerId,
            providerName = providerName,
            deviceManufacturer = env.manufacturer,
            deviceModel = env.model,
            androidVersion = env.androidVersion,
            apiLevel = env.apiLevel,
            defaultDialerPackage = env.defaultDialerPackage,
            summary = "Android ${env.androidVersion} restricts two-way SIM call audio capture to preloaded system-privileged dialers holding CAPTURE_AUDIO_OUTPUT.",
            diagnosticDetails = details
        )
    }

    companion object {
        const val DEFAULT_PROVIDER_ID = "android-standard"
        const val DEFAULT_PROVIDER_NAME = "Android Standard Telephony"
    }
}
