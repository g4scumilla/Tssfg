package com.kuafi.callrecording.api

/**
 * Canonical states for call recording capability and active session lifecycle.
 */
enum class RecordingState {
    /** A legitimate, OS-permitted recording provider is available and ready to record. */
    AVAILABLE,

    /** Hardware supports telephony, but Android OS or OEM security restricts two-way call audio capture. */
    UNAVAILABLE_OS_RESTRICTED,

    /** Device hardware or platform lacks telephony/microphone support for call recording. */
    NOT_SUPPORTED,

    /** A real, active call recording session is currently capturing audio. */
    RECORDING,

    /** Recording failed or encountered an unexpected runtime error. */
    ERROR
}

/**
 * Snapshot representing the current recording state, elapsed duration, and diagnostics.
 */
data class RecordingStatusSnapshot(
    val state: RecordingState,
    val callId: String? = null,
    val elapsedSeconds: Long = 0L,
    val outputLocation: String? = null,
    val providerId: String? = null,
    val diagnosticMessage: String = "",
    val capability: RecordingCapability? = null
)
