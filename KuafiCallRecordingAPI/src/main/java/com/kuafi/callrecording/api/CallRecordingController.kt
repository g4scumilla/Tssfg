package com.kuafi.callrecording.api

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * UI-independent coordinator for call recording capability discovery and active session lifecycle.
 *
 * Kuafi Phone interacts solely with [CallRecordingController] and never couples its UI to a specific
 * OEM or system recording implementation. Future legitimate providers can be plugged in via
 * [registerProvider].
 */
class CallRecordingController(
    private val context: Context,
    initialProviders: List<CallRecordingProvider> = listOf(VivoRecordingBridge()),
    private val compatibilityChecker: AndroidRecordingCompatibilityChecker = AndroidRecordingCompatibilityChecker(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) {
    private val appContext: Context = context.applicationContext
    private val providers = initialProviders.toMutableList()
    private var activeProvider: CallRecordingProvider? = null
    private var timerJob: Job? = null

    private val _capability = MutableStateFlow(evaluateBestCapability())
    val capability: StateFlow<RecordingCapability> = _capability.asStateFlow()

    private val _status = MutableStateFlow(snapshotFromCapability(_capability.value))
    val status: StateFlow<RecordingStatusSnapshot> = _status.asStateFlow()

    /**
     * Registers an additional [CallRecordingProvider] (evaluated with highest priority) so a
     * legitimate OEM or privileged implementation can be integrated without changing dialer UI.
     */
    fun registerProvider(provider: CallRecordingProvider, highestPriority: Boolean = true) {
        providers.removeAll { it.providerId == provider.providerId }
        if (highestPriority) {
            providers.add(0, provider)
        } else {
            providers.add(provider)
        }
        refreshCapability()
    }

    fun refreshCapability(): RecordingCapability {
        val resolved = evaluateBestCapability()
        _capability.value = resolved
        if (_status.value.state != RecordingState.RECORDING) {
            _status.value = snapshotFromCapability(resolved, callId = _status.value.callId)
        }
        return resolved
    }

    fun prepareForCall(callId: String): RecordingStatusSnapshot {
        val cap = evaluateBestCapability()
        _capability.value = cap
        val snapshot = snapshotFromCapability(cap, callId = callId)
        _status.value = snapshot
        return snapshot
    }

    suspend fun startRecording(callId: String, phoneNumber: String? = null): RecordingResult {
        val cap = evaluateBestCapability()
        _capability.value = cap

        if (cap.state != RecordingState.AVAILABLE) {
            _status.value = snapshotFromCapability(cap, callId = callId)
            return RecordingResult.Unavailable(cap.state, cap.summary)
        }

        val provider = providers.firstOrNull { it.probeCapability(appContext).state == RecordingState.AVAILABLE }
        if (provider == null) {
            val fallback = compatibilityChecker.check(appContext)
            _status.value = snapshotFromCapability(fallback, callId = callId)
            return RecordingResult.Unavailable(fallback.state, fallback.summary)
        }

        return when (val result = provider.startRecording(appContext, callId, phoneNumber)) {
            is RecordingResult.Started -> {
                activeProvider = provider
                startElapsedTimer(callId, result.startedAtMillis, result.outputLocation, provider.providerId, cap)
                result
            }
            is RecordingResult.Unavailable -> {
                _status.value = RecordingStatusSnapshot(
                    state = result.state,
                    callId = callId,
                    diagnosticMessage = result.reason,
                    providerId = provider.providerId,
                    capability = cap
                )
                result
            }
            is RecordingResult.Error -> {
                _status.value = RecordingStatusSnapshot(
                    state = RecordingState.ERROR,
                    callId = callId,
                    diagnosticMessage = result.message,
                    providerId = provider.providerId,
                    capability = cap
                )
                result
            }
            is RecordingResult.Stopped -> result
        }
    }

    suspend fun stopRecording(callId: String): RecordingResult {
        val provider = activeProvider ?: return RecordingResult.Unavailable(
            state = _capability.value.state,
            reason = "No active recording session to stop."
        )
        timerJob?.cancel()
        timerJob = null

        val result = provider.stopRecording(callId)
        activeProvider = null
        val cap = refreshCapability()
        _status.value = when (result) {
            is RecordingResult.Error -> RecordingStatusSnapshot(
                state = RecordingState.ERROR,
                callId = callId,
                diagnosticMessage = result.message,
                providerId = provider.providerId,
                capability = cap
            )
            else -> snapshotFromCapability(cap, callId = callId)
        }
        return result
    }

    fun onCallEnded(callId: String) {
        if (_status.value.callId == callId || _status.value.state == RecordingState.RECORDING) {
            timerJob?.cancel()
            timerJob = null
            activeProvider = null
            val cap = refreshCapability()
            _status.value = snapshotFromCapability(cap, callId = null)
        }
    }

    fun release() {
        timerJob?.cancel()
        timerJob = null
        scope.cancel()
    }

    private fun startElapsedTimer(
        callId: String,
        startedAtMillis: Long,
        outputLocation: String?,
        providerId: String,
        cap: RecordingCapability
    ) {
        timerJob?.cancel()
        _status.value = RecordingStatusSnapshot(
            state = RecordingState.RECORDING,
            callId = callId,
            elapsedSeconds = 0L,
            outputLocation = outputLocation,
            providerId = providerId,
            diagnosticMessage = "Recording active",
            capability = cap
        )
        timerJob = scope.launch {
            while (true) {
                delay(1000L)
                val elapsed = ((System.currentTimeMillis() - startedAtMillis) / 1000L).coerceAtLeast(0L)
                _status.value = RecordingStatusSnapshot(
                    state = RecordingState.RECORDING,
                    callId = callId,
                    elapsedSeconds = elapsed,
                    outputLocation = outputLocation,
                    providerId = providerId,
                    diagnosticMessage = "Recording active",
                    capability = cap
                )
            }
        }
    }

    private fun evaluateBestCapability(): RecordingCapability {
        if (providers.isEmpty()) {
            return compatibilityChecker.check(appContext)
        }
        val probed = providers.map { it.probeCapability(appContext) }
        return probed.firstOrNull { it.state == RecordingState.AVAILABLE }
            ?: probed.firstOrNull { it.state == RecordingState.UNAVAILABLE_OS_RESTRICTED }
            ?: probed.first()
    }

    private fun snapshotFromCapability(
        capability: RecordingCapability,
        callId: String? = null
    ): RecordingStatusSnapshot {
        return RecordingStatusSnapshot(
            state = capability.state,
            callId = callId,
            elapsedSeconds = 0L,
            outputLocation = null,
            providerId = capability.providerId,
            diagnosticMessage = capability.summary,
            capability = capability
        )
    }
}
