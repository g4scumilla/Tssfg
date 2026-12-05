package com.kuafi.callrecording.api

import android.content.Context

/**
 * Integration adapter investigating Vivo / Funtouch OS / OriginOS call recording compatibility
 * using strictly documented Android platform APIs.
 *
 * Policy & Security Guarantees:
 * - Investigates only documented Android APIs (Build metadata, PackageManager features,
 *   TelecomManager / RoleManager dialer status, and standard CAPTURE_AUDIO_OUTPUT permission checks).
 * - Does NOT invent or query undocumented Vivo service names, broadcast actions, provider authorities,
 *   or attempt to bypass signature|privileged permissions.
 * - Returns [RecordingState.UNAVAILABLE_OS_RESTRICTED] with diagnostics when no legitimate integration
 *   is permitted.
 */
class VivoRecordingBridge(
    private val environmentInspector: DeviceEnvironmentInspector = AndroidDeviceEnvironmentInspector(),
    private val compatibilityChecker: AndroidRecordingCompatibilityChecker =
        AndroidRecordingCompatibilityChecker(environmentInspector)
) : CallRecordingProvider {

    override val providerId: String = PROVIDER_ID
    override val providerName: String = PROVIDER_NAME

    override fun probeCapability(context: Context): RecordingCapability {
        val env = environmentInspector.inspect(context)
        val base = compatibilityChecker.evaluate(env, providerId, providerName)
        val isVivoDevice = env.manufacturer.equals("vivo", ignoreCase = true) ||
            env.brand.equals("vivo", ignoreCase = true) ||
            env.manufacturer.equals("iqoo", ignoreCase = true) ||
            env.brand.equals("iqoo", ignoreCase = true)

        if (base.state == RecordingState.NOT_SUPPORTED || base.state == RecordingState.AVAILABLE) {
            return base
        }

        if (!isVivoDevice) {
            return base.copy(
                diagnosticDetails = base.diagnosticDetails +
                    "VivoRecordingBridge: Device (${env.manufacturer} ${env.model}) is not a Vivo/iQOO handset; no Vivo OEM bridge applies."
            )
        }

        val vivoDetails = buildList {
            addAll(base.diagnosticDetails)
            add("Vivo OEM Inspection (${env.manufacturer} ${env.model}): Vivo provides no documented public SDK, bound Service, ContentProvider, or Broadcast API for third-party SIM call recording.")
            add("Built-in Vivo recording relies on platform-signed system privileges unavailable to third-party APKs without violating Android security boundaries.")
        }

        return base.copy(
            state = RecordingState.UNAVAILABLE_OS_RESTRICTED,
            summary = "SIM call recording is unavailable on ${env.manufacturer} ${env.model} (Android ${env.androidVersion}): no documented public Vivo recording API exists and CAPTURE_AUDIO_OUTPUT is restricted to system apps.",
            diagnosticDetails = vivoDetails
        )
    }

    override suspend fun startRecording(
        context: Context,
        callId: String,
        phoneNumber: String?
    ): RecordingResult {
        val capability = probeCapability(context)
        return when (capability.state) {
            RecordingState.NOT_SUPPORTED -> RecordingResult.Unavailable(
                state = RecordingState.NOT_SUPPORTED,
                reason = capability.summary
            )
            RecordingState.UNAVAILABLE_OS_RESTRICTED -> RecordingResult.Unavailable(
                state = RecordingState.UNAVAILABLE_OS_RESTRICTED,
                reason = capability.summary
            )
            RecordingState.AVAILABLE -> RecordingResult.Unavailable(
                state = RecordingState.UNAVAILABLE_OS_RESTRICTED,
                reason = "CAPTURE_AUDIO_OUTPUT is granted, but VivoRecordingBridge has no concrete audio capture backend attached. Register an authorized CallRecordingProvider."
            )
            RecordingState.RECORDING, RecordingState.ERROR -> RecordingResult.Error(
                message = "Invalid capability state for startRecording: ${capability.state}"
            )
        }
    }

    override suspend fun stopRecording(callId: String): RecordingResult {
        return RecordingResult.Unavailable(
            state = RecordingState.UNAVAILABLE_OS_RESTRICTED,
            reason = "No active recording session managed by VivoRecordingBridge."
        )
    }

    companion object {
        const val PROVIDER_ID = "vivo-recording-bridge"
        const val PROVIDER_NAME = "Vivo Recording Bridge"
    }
}
