package com.kuafi.callrecording.api

import android.content.Context
import android.content.ContextWrapper
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KuafiCallRecordingApiTest {

    private fun fakeContext(): Context = object : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
        override fun getPackageName(): String = "com.kuafi.phone"
    }

    private fun vivoY300Env(
        hasCaptureAudioOutput: Boolean = false,
        isSystemApp: Boolean = false
    ) = DeviceEnvironmentSnapshot(
        manufacturer = "vivo",
        brand = "vivo",
        model = "V2416 (Vivo Y300 5G)",
        androidVersion = "14",
        apiLevel = 34,
        hasTelephonyFeature = true,
        hasMicrophoneFeature = true,
        isSystemApp = isSystemApp,
        hasCaptureAudioOutputPermission = hasCaptureAudioOutput,
        defaultDialerPackage = "com.kuafi.phone",
        isCurrentAppDefaultDialer = true
    )

    @Test
    fun `checker returns NOT_SUPPORTED when telephony or microphone feature is missing`() {
        val checker = AndroidRecordingCompatibilityChecker {
            vivoY300Env().copy(hasTelephonyFeature = false)
        }
        val cap = checker.check(fakeContext())
        assertEquals(RecordingState.NOT_SUPPORTED, cap.state)
        assertFalse(cap.isTelephonySupported)
    }

    @Test
    fun `checker returns UNAVAILABLE_OS_RESTRICTED for third-party APK on Android 14`() {
        val checker = AndroidRecordingCompatibilityChecker {
            vivoY300Env(hasCaptureAudioOutput = false, isSystemApp = false)
        }
        val cap = checker.check(fakeContext())
        assertEquals(RecordingState.UNAVAILABLE_OS_RESTRICTED, cap.state)
        assertFalse(cap.hasCaptureAudioOutputPermission)
        assertTrue(cap.diagnosticDetails.any { it.contains("CAPTURE_AUDIO_OUTPUT") })
    }

    @Test
    fun `checker returns AVAILABLE only when system privileged and CAPTURE_AUDIO_OUTPUT granted`() {
        val checker = AndroidRecordingCompatibilityChecker {
            vivoY300Env(hasCaptureAudioOutput = true, isSystemApp = true)
        }
        val cap = checker.check(fakeContext())
        assertEquals(RecordingState.AVAILABLE, cap.state)
        assertTrue(cap.hasCaptureAudioOutputPermission)
        assertTrue(cap.isSystemPrivilegedApp)
    }

    @Test
    fun `VivoRecordingBridge returns UNAVAILABLE_OS_RESTRICTED with Vivo diagnostics on Vivo Y300 5G`() = runTest {
        val inspector = DeviceEnvironmentInspector { vivoY300Env() }
        val bridge = VivoRecordingBridge(inspector)
        val context = fakeContext()

        val cap = bridge.probeCapability(context)
        assertEquals(RecordingState.UNAVAILABLE_OS_RESTRICTED, cap.state)
        assertEquals(VivoRecordingBridge.PROVIDER_ID, cap.providerId)
        assertTrue(cap.summary.contains("vivo", ignoreCase = true))
        assertTrue(cap.diagnosticDetails.any { it.contains("Vivo OEM Inspection") })

        val startResult = bridge.startRecording(context, callId = "call-1")
        assertTrue(startResult is RecordingResult.Unavailable)
        assertEquals(
            RecordingState.UNAVAILABLE_OS_RESTRICTED,
            (startResult as RecordingResult.Unavailable).state
        )
    }

    @Test
    fun `CallRecordingController transitions through AVAILABLE, RECORDING, ERROR, and cleanup`() = runTest {
        val context = fakeContext()
        val inspector = DeviceEnvironmentInspector { vivoY300Env() }
        val controller = CallRecordingController(
            context = context,
            initialProviders = listOf(VivoRecordingBridge(inspector))
        )

        // Initially restricted on third-party Vivo Y300 5G
        assertEquals(RecordingState.UNAVAILABLE_OS_RESTRICTED, controller.status.value.state)
        val blockedResult = controller.startRecording("call-42")
        assertTrue(blockedResult is RecordingResult.Unavailable)
        assertEquals(RecordingState.UNAVAILABLE_OS_RESTRICTED, controller.status.value.state)

        // Plug in a future authorized provider without touching UI
        var shouldFailNextStart = false
        val authorizedProvider = object : CallRecordingProvider {
            override val providerId: String = "authorized-oem-provider"
            override val providerName: String = "Authorized OEM Provider"

            override fun probeCapability(context: Context): RecordingCapability {
                return RecordingCapability(
                    state = RecordingState.AVAILABLE,
                    isTelephonySupported = true,
                    isMicrophoneSupported = true,
                    hasCaptureAudioOutputPermission = true,
                    isSystemPrivilegedApp = true,
                    providerId = providerId,
                    providerName = providerName,
                    deviceManufacturer = "vivo",
                    deviceModel = "Vivo Y300 5G",
                    androidVersion = "14",
                    apiLevel = 34,
                    defaultDialerPackage = "com.kuafi.phone",
                    summary = "Authorized recording available",
                    diagnosticDetails = listOf("Authorized test provider")
                )
            }

            override suspend fun startRecording(
                context: Context,
                callId: String,
                phoneNumber: String?
            ): RecordingResult {
                if (shouldFailNextStart) {
                    return RecordingResult.Error("Audio HAL busy")
                }
                return RecordingResult.Started(
                    callId = callId,
                    outputLocation = "content://recordings/$callId.m4a",
                    startedAtMillis = System.currentTimeMillis()
                )
            }

            override suspend fun stopRecording(callId: String): RecordingResult {
                return RecordingResult.Stopped(
                    callId = callId,
                    outputLocation = "content://recordings/$callId.m4a",
                    durationSeconds = 5L
                )
            }
        }

        controller.registerProvider(authorizedProvider)
        assertEquals(RecordingState.AVAILABLE, controller.capability.value.state)

        val started = controller.startRecording("call-99", "+8801700000000")
        assertTrue(started is RecordingResult.Started)
        assertEquals(RecordingState.RECORDING, controller.status.value.state)
        assertEquals("call-99", controller.status.value.callId)

        val stopped = controller.stopRecording("call-99")
        assertTrue(stopped is RecordingResult.Stopped)
        assertEquals(RecordingState.AVAILABLE, controller.status.value.state)

        shouldFailNextStart = true
        val errored = controller.startRecording("call-100")
        assertTrue(errored is RecordingResult.Error)
        assertEquals(RecordingState.ERROR, controller.status.value.state)

        controller.onCallEnded("call-100")
        assertEquals(RecordingState.AVAILABLE, controller.status.value.state)
        controller.release()
    }
}
