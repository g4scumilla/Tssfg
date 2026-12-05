package com.kuafi.callrecording.api

/**
 * Describes whether and why a device/provider supports legitimate SIM call recording.
 */
data class RecordingCapability(
    val state: RecordingState,
    val isTelephonySupported: Boolean,
    val isMicrophoneSupported: Boolean,
    val hasCaptureAudioOutputPermission: Boolean,
    val isSystemPrivilegedApp: Boolean,
    val providerId: String,
    val providerName: String,
    val deviceManufacturer: String,
    val deviceModel: String,
    val androidVersion: String,
    val apiLevel: Int,
    val defaultDialerPackage: String?,
    val summary: String,
    val diagnosticDetails: List<String>,
    val checkedAtMillis: Long = System.currentTimeMillis()
)
