package com.example.telecom

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.core.content.ContextCompat
import com.example.data.DialerRepository
import com.example.data.PhoneNumberUtilsHelper
import com.example.model.CallPlacementResult
import com.kuafi.callrecording.api.CallRecordingController
import com.kuafi.callrecording.api.RecordingCapability
import com.kuafi.callrecording.api.RecordingState
import com.kuafi.callrecording.api.RecordingStatusSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class CallUiStatus(val label: String) {
    DIALING("Dialing…"),
    RINGING("Incoming Call"),
    CONNECTING("Connecting…"),
    ACTIVE("Connected"),
    HOLDING("On Hold"),
    DISCONNECTING("Ending…"),
    DISCONNECTED("Call Ended")
}

enum class AudioRouteOption(val label: String) {
    EARPIECE("Phone"),
    SPEAKER("Speaker"),
    BLUETOOTH("Bluetooth"),
    WIRED_HEADSET("Headset")
}

data class ActiveCallUiState(
    val callId: String,
    val number: String,
    val formattedNumber: String,
    val callerName: String?,
    val status: CallUiStatus,
    val connectTimeMillis: Long,
    val simLabel: String?,
    val isMuted: Boolean,
    val audioRoute: AudioRouteOption,
    val supportedRoutes: List<AudioRouteOption>,
    val canHold: Boolean,
    val isIncoming: Boolean,
    val recordingStatus: RecordingStatusSnapshot
)

object CallManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var recordingController: CallRecordingController? = null

    private fun getRecordingController(context: Context): CallRecordingController {
        return recordingController ?: CallRecordingController(context.applicationContext).also {
            recordingController = it
        }
    }

    private val _activeCall = MutableStateFlow<ActiveCallUiState?>(null)
    val activeCall: StateFlow<ActiveCallUiState?> = _activeCall.asStateFlow()

    private var currentCall: Call? = null
    private var inCallService: InCallService? = null
    private var appContext: Context? = null

    fun attachService(service: InCallService) {
        inCallService = service
        appContext = service.applicationContext
    }

    fun detachService(service: InCallService) {
        if (inCallService === service) {
            inCallService = null
        }
    }

    fun onCallAdded(context: Context, call: Call) {
        appContext = context.applicationContext
        currentCall = call
        publishCallSnapshot(context.applicationContext, call)

        val number = extractNumber(call)
        if (number.isNotBlank()) {
            scope.launch {
                val resolvedName = DialerRepository(context.applicationContext).lookupCallerName(number)
                if (!resolvedName.isNullOrBlank() && currentCall === call) {
                    _activeCall.value = _activeCall.value?.copy(callerName = resolvedName)
                    refreshNotification(context.applicationContext)
                }
            }
        }
    }

    fun onCallUpdated(context: Context, call: Call) {
        if (currentCall === call || currentCall == null) {
            currentCall = call
            publishCallSnapshot(context.applicationContext, call)
        }
    }

    fun onCallRemoved(context: Context, call: Call) {
        if (currentCall === call) {
            val callId = System.identityHashCode(call).toString()
            recordingController?.onCallEnded(callId)
            currentCall = null
            _activeCall.value = null
            CallNotificationHelper.cancelAllCallNotifications(context)
        }
    }

    fun onAudioStateChanged(audioState: CallAudioState) {
        val current = _activeCall.value ?: return
        val route = mapRoute(audioState.route)
        val supported = buildSupportedRoutes(audioState.supportedRouteMask)
        _activeCall.value = current.copy(
            isMuted = audioState.isMuted,
            audioRoute = route,
            supportedRoutes = supported
        )
    }

    private fun publishCallSnapshot(context: Context, call: Call) {
        val details = call.details
        val rawNumber = extractNumber(call)
        val formattedNumber = if (rawNumber.isBlank()) "Private Number" else PhoneNumberUtilsHelper.formatForDisplay(rawNumber)
        val existingName = _activeCall.value?.takeIf { it.number == rawNumber }?.callerName
        val detailName = details?.callerDisplayName?.takeIf { it.isNotBlank() }
            ?: details?.contactDisplayName?.takeIf { it.isNotBlank() }
            ?: existingName

        val state = mapState(getCallStateCompat(call))
        val isIncoming = state == CallUiStatus.RINGING ||
            (details?.callDirection == Call.Details.DIRECTION_INCOMING && state != CallUiStatus.DIALING)
        val audioState = inCallService?.callAudioState
        val route = audioState?.let { mapRoute(it.route) } ?: AudioRouteOption.EARPIECE
        val supported = audioState?.let { buildSupportedRoutes(it.supportedRouteMask) }
            ?: listOf(AudioRouteOption.EARPIECE, AudioRouteOption.SPEAKER)

        val simLabel = details?.accountHandle?.id?.takeIf { it.isNotBlank() }?.let { id ->
            if (id.length <= 8) "SIM ($id)" else "SIM"
        }

        val canHold = details != null &&
            ((details.callCapabilities and Call.Details.CAPABILITY_HOLD) != 0 ||
                (details.callCapabilities and Call.Details.CAPABILITY_SUPPORT_HOLD) != 0)

        val callId = System.identityHashCode(call).toString()
        val recordingStatus = _activeCall.value?.takeIf { it.callId == callId }?.recordingStatus
            ?: getRecordingController(context).prepareForCall(callId)

        _activeCall.value = ActiveCallUiState(
            callId = callId,
            number = rawNumber,
            formattedNumber = formattedNumber,
            callerName = detailName,
            status = state,
            connectTimeMillis = details?.connectTimeMillis ?: 0L,
            simLabel = simLabel,
            isMuted = audioState?.isMuted ?: false,
            audioRoute = route,
            supportedRoutes = supported,
            canHold = canHold,
            isIncoming = isIncoming,
            recordingStatus = recordingStatus
        )

        refreshNotification(context)
    }

    private fun refreshNotification(context: Context) {
        val state = _activeCall.value ?: return
        val title = state.callerName ?: state.formattedNumber
        when (state.status) {
            CallUiStatus.RINGING -> {
                CallNotificationHelper.showIncomingCallNotification(
                    context = context,
                    displayTitle = title,
                    displaySubtitle = if (state.callerName != null) "Incoming call • ${state.formattedNumber}" else "Incoming SIM call"
                )
            }
            CallUiStatus.DISCONNECTED -> {
                CallNotificationHelper.cancelAllCallNotifications(context)
            }
            else -> {
                CallNotificationHelper.showOngoingCallNotification(
                    context = context,
                    displayTitle = title,
                    statusText = state.status.label
                )
            }
        }
    }

    fun answer() {
        currentCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun reject() {
        val call = currentCall ?: return
        if (getCallStateCompat(call) == Call.STATE_RINGING) {
            call.reject(false, null)
        } else {
            call.disconnect()
        }
    }

    fun disconnect() {
        currentCall?.disconnect()
    }

    fun toggleMute() {
        val service = inCallService ?: return
        val nextMuted = !(_activeCall.value?.isMuted ?: false)
        service.setMuted(nextMuted)
    }

    fun toggleSpeaker() {
        val current = _activeCall.value?.audioRoute ?: AudioRouteOption.EARPIECE
        val target = if (current == AudioRouteOption.SPEAKER) {
            if (_activeCall.value?.supportedRoutes?.contains(AudioRouteOption.BLUETOOTH) == true) {
                AudioRouteOption.BLUETOOTH
            } else {
                AudioRouteOption.EARPIECE
            }
        } else {
            AudioRouteOption.SPEAKER
        }
        setAudioRoute(target)
    }

    @Suppress("DEPRECATION")
    fun setAudioRoute(option: AudioRouteOption) {
        val service = inCallService ?: return
        val mask = when (option) {
            AudioRouteOption.EARPIECE -> CallAudioState.ROUTE_EARPIECE
            AudioRouteOption.SPEAKER -> CallAudioState.ROUTE_SPEAKER
            AudioRouteOption.BLUETOOTH -> CallAudioState.ROUTE_BLUETOOTH
            AudioRouteOption.WIRED_HEADSET -> CallAudioState.ROUTE_WIRED_HEADSET
        }
        service.setAudioRoute(mask)
    }

    fun toggleHold() {
        val call = currentCall ?: return
        if (getCallStateCompat(call) == Call.STATE_HOLDING) {
            call.unhold()
        } else {
            call.hold()
        }
    }

    fun playDtmf(digit: Char) {
        currentCall?.playDtmfTone(digit)
    }

    fun stopDtmf() {
        currentCall?.stopDtmfTone()
    }

    fun inspectRecordingCapability(context: Context): RecordingCapability =
        getRecordingController(context).refreshCapability()

    @SuppressLint("MissingPermission")
    fun placeOutgoingCall(
        context: Context,
        phoneNumber: String,
        accountHandle: PhoneAccountHandle? = null
    ): CallPlacementResult {
        val cleanNumber = phoneNumber.trim()
        if (cleanNumber.isEmpty()) {
            return CallPlacementResult.Failed("Enter a valid phone number first.")
        }

        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val uri = Uri.fromParts("tel", cleanNumber, null)

        if (!hasCallPermission) {
            return try {
                val dialIntent = Intent(Intent.ACTION_DIAL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(dialIntent)
                CallPlacementResult.OpenedSystemDialer(
                    "Phone call permission is not granted. Opened dialer for manual confirmation."
                )
            } catch (e: Exception) {
                CallPlacementResult.Failed(e.localizedMessage ?: "Unable to open dialer.")
            }
        }

        return try {
            val telecomManager = context.getSystemService(TelecomManager::class.java)
            if (telecomManager != null) {
                val extras = Bundle().apply {
                    if (accountHandle != null) {
                        putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, accountHandle)
                    }
                }
                telecomManager.placeCall(uri, extras)
                CallPlacementResult.Placed
            } else {
                val callIntent = Intent(Intent.ACTION_CALL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (accountHandle != null) {
                        putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, accountHandle)
                    }
                }
                context.startActivity(callIntent)
                CallPlacementResult.Placed
            }
        } catch (se: SecurityException) {
            CallPlacementResult.Failed("Telecom denied placing the call: ${se.localizedMessage ?: "permission required"}")
        } catch (e: Exception) {
            CallPlacementResult.Failed("Could not place call: ${e.localizedMessage ?: "unknown error"}")
        }
    }

    private fun extractNumber(call: Call): String {
        val handle = call.details?.handle
        return handle?.schemeSpecificPart?.trim().orEmpty()
    }

    @Suppress("DEPRECATION")
    private fun getCallStateCompat(call: Call): Int {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            call.details.state
        } else {
            call.state
        }
    }

    private fun mapState(state: Int): CallUiStatus = when (state) {
        Call.STATE_NEW, Call.STATE_DIALING -> CallUiStatus.DIALING
        Call.STATE_RINGING -> CallUiStatus.RINGING
        Call.STATE_CONNECTING, Call.STATE_SELECT_PHONE_ACCOUNT, Call.STATE_PULLING_CALL -> CallUiStatus.CONNECTING
        Call.STATE_ACTIVE -> CallUiStatus.ACTIVE
        Call.STATE_HOLDING -> CallUiStatus.HOLDING
        Call.STATE_DISCONNECTING -> CallUiStatus.DISCONNECTING
        Call.STATE_DISCONNECTED -> CallUiStatus.DISCONNECTED
        else -> CallUiStatus.CONNECTING
    }

    private fun mapRoute(route: Int): AudioRouteOption = when (route) {
        CallAudioState.ROUTE_SPEAKER -> AudioRouteOption.SPEAKER
        CallAudioState.ROUTE_BLUETOOTH -> AudioRouteOption.BLUETOOTH
        CallAudioState.ROUTE_WIRED_HEADSET -> AudioRouteOption.WIRED_HEADSET
        else -> AudioRouteOption.EARPIECE
    }

    private fun buildSupportedRoutes(mask: Int): List<AudioRouteOption> {
        val routes = mutableListOf<AudioRouteOption>()
        if ((mask and CallAudioState.ROUTE_EARPIECE) != 0) routes.add(AudioRouteOption.EARPIECE)
        if ((mask and CallAudioState.ROUTE_WIRED_HEADSET) != 0) routes.add(AudioRouteOption.WIRED_HEADSET)
        if ((mask and CallAudioState.ROUTE_SPEAKER) != 0) routes.add(AudioRouteOption.SPEAKER)
        if ((mask and CallAudioState.ROUTE_BLUETOOTH) != 0) routes.add(AudioRouteOption.BLUETOOTH)
        return routes.ifEmpty { listOf(AudioRouteOption.EARPIECE, AudioRouteOption.SPEAKER) }
    }
}
