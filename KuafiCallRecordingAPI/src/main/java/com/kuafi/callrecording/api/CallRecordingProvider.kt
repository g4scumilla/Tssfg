package com.kuafi.callrecording.api

import android.content.Context

/**
 * Result of attempting to start or stop a call recording session.
 */
sealed interface RecordingResult {
    data class Started(
        val callId: String,
        val outputLocation: String?,
        val startedAtMillis: Long
    ) : RecordingResult

    data class Stopped(
        val callId: String,
        val outputLocation: String?,
        val durationSeconds: Long
    ) : RecordingResult

    data class Unavailable(
        val state: RecordingState,
        val reason: String
    ) : RecordingResult

    data class Error(
        val message: String,
        val cause: Throwable? = null
    ) : RecordingResult
}

/**
 * Contract for any legitimate call recording backend (system-privileged, OEM-authorized, or custom).
 * Implementations must never fabricate recording activity or bypass OS security restrictions.
 */
interface CallRecordingProvider {
    val providerId: String
    val providerName: String

    /** Probes current device and OS compatibility without mutating state. */
    fun probeCapability(context: Context): RecordingCapability

    /** Starts a real recording session for [callId] if permitted; otherwise returns Unavailable or Error. */
    suspend fun startRecording(context: Context, callId: String, phoneNumber: String? = null): RecordingResult

    /** Stops an active recording session for [callId]. */
    suspend fun stopRecording(callId: String): RecordingResult

    /** Returns the currently active session snapshot for [callId], if any. */
    fun getActiveSession(callId: String): RecordingStatusSnapshot? = null
}
