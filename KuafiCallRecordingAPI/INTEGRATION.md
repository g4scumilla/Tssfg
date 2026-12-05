# KuafiCallRecordingAPI Integration Guide

`KuafiCallRecordingAPI` is an independent Kotlin Android library module (`com.kuafi.callrecording.api`) with zero dependencies on Jetpack Compose or Kuafi Phone UI components.

## 1. Gradle Setup

Ensure the module is included in `settings.gradle.kts`:

```kotlin
include(":app")
include(":KuafiCallRecordingAPI")
```

Add the module dependency in `app/build.gradle.kts`:

```kotlin
dependencies {
    implementation(project(":KuafiCallRecordingAPI"))
}
```

## 2. Core Components

- `CallRecordingProvider`: Contract for any call recording backend.
- `CallRecordingController`: UI-independent orchestrator exposing `capability: StateFlow<RecordingCapability>` and `status: StateFlow<RecordingStatusSnapshot>`.
- `VivoRecordingBridge`: Integration adapter investigating Vivo/iQOO compatibility strictly via documented Android APIs (returns `RecordingState.UNAVAILABLE_OS_RESTRICTED` with diagnostics when `CAPTURE_AUDIO_OUTPUT` is restricted).
- `AndroidRecordingCompatibilityChecker`: Evaluates telephony/microphone hardware (`NOT_SUPPORTED`), system privileges (`AVAILABLE`), and OS restrictions (`UNAVAILABLE_OS_RESTRICTED`).
- `RecordingCapability` & `RecordingState`: `AVAILABLE`, `UNAVAILABLE_OS_RESTRICTED`, `NOT_SUPPORTED`, `RECORDING`, `ERROR`.

## 3. Observing Capability & Call Lifecycle in a Dialer

Initialize `CallRecordingController` in your `Application` or `CallManager`:

```kotlin
val recordingController = CallRecordingController(context = applicationContext)
```

Bind call lifecycle events from `InCallService`:

```kotlin
// When a call starts:
recordingController.prepareForCall(callId)

// Observe RecordingStatusSnapshot in UI or ViewModel:
val status by recordingController.status.collectAsStateWithLifecycle()
when (status.state) {
    RecordingState.AVAILABLE -> { /* Enable start-recording control */ }
    RecordingState.RECORDING -> { /* Show persistent REC indicator + status.elapsedSeconds */ }
    RecordingState.UNAVAILABLE_OS_RESTRICTED -> { /* Show honest OS limitation notice */ }
    RecordingState.NOT_SUPPORTED -> { /* Hide or mark hardware unsupported */ }
    RecordingState.ERROR -> { /* Show status.diagnosticMessage */ }
}

// When the call ends:
recordingController.onCallEnded(callId)
```

## 4. Plugging In a Future Legitimate Provider

When an OEM-authorized or system-privileged recording implementation becomes available, implement `CallRecordingProvider` and register it without redesigning the dialer UI:

```kotlin
class MyPrivilegedRecordingProvider : CallRecordingProvider {
    override val providerId = "oem-authorized"
    override val providerName = "Authorized Call Recorder"

    override fun probeCapability(context: Context): RecordingCapability {
        // Verify CAPTURE_AUDIO_OUTPUT / hardware before returning RecordingState.AVAILABLE
        TODO()
    }

    override suspend fun startRecording(
        context: Context,
        callId: String,
        phoneNumber: String?
    ): RecordingResult {
        TODO()
    }

    override suspend fun stopRecording(callId: String): RecordingResult {
        TODO()
    }
}

recordingController.registerProvider(MyPrivilegedRecordingProvider())
```
