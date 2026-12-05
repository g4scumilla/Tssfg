package com.example.ui.incall

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.PhoneNumberUtilsHelper
import com.example.telecom.ActiveCallUiState
import com.example.telecom.AudioRouteOption
import com.example.telecom.CallManager
import com.example.telecom.CallUiStatus
import com.kuafi.callrecording.api.RecordingState
import com.kuafi.callrecording.api.RecordingStatusSnapshot
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.CallGreen
import com.example.ui.theme.CallRed
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.KuafiPhoneTheme
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.NavySecondary
import kotlinx.coroutines.delay

class InCallActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenBehavior()
        enableEdgeToEdge()

        setContent {
            KuafiPhoneTheme(darkTheme = true) {
                val activeCall by CallManager.activeCall.collectAsStateWithLifecycle()

                LaunchedEffect(activeCall) {
                    if (activeCall == null || activeCall?.status == CallUiStatus.DISCONNECTED) {
                        delay(450)
                        if (CallManager.activeCall.value == null) {
                            finish()
                        }
                    }
                }

                val call = activeCall
                if (call != null) {
                    InCallScreen(
                        call = call,
                        onAnswer = { CallManager.answer() },
                        onDecline = { CallManager.reject() },
                        onEndCall = { CallManager.disconnect() },
                        onToggleMute = { CallManager.toggleMute() },
                        onToggleSpeaker = { CallManager.toggleSpeaker() },
                        onSelectAudioRoute = { CallManager.setAudioRoute(it) },
                        onToggleHold = { CallManager.toggleHold() },
                        onDtmfDigit = { digit ->
                            CallManager.playDtmf(digit)
                            CallManager.stopDtmf()
                        }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(NavyDeep, NavyPrimary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No active call",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }

    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InCallScreen(
    call: ActiveCallUiState,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onEndCall: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onSelectAudioRoute: (AudioRouteOption) -> Unit,
    onToggleHold: () -> Unit,
    onDtmfDigit: (Char) -> Unit
) {
    var showDtmfSheet by remember { mutableStateOf(false) }
    var showRecordingInfoSheet by remember { mutableStateOf(false) }
    var showAudioRouteSheet by remember { mutableStateOf(false) }

    var elapsedSeconds by remember(call.callId, call.connectTimeMillis) { mutableLongStateOf(0L) }
    LaunchedEffect(call.callId, call.status, call.connectTimeMillis) {
        if (call.status == CallUiStatus.ACTIVE || call.status == CallUiStatus.HOLDING) {
            val baseTime = if (call.connectTimeMillis > 0L) call.connectTimeMillis else System.currentTimeMillis()
            while (true) {
                elapsedSeconds = ((System.currentTimeMillis() - baseTime) / 1000L).coerceAtLeast(0L)
                delay(500L)
            }
        } else {
            elapsedSeconds = 0L
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "ringPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(NavyDeep, NavyPrimary, NavySecondary)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Status + Recording Area
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!call.simLabel.isNullOrBlank()) {
                    Surface(
                        color = Color.White.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SimCard,
                                contentDescription = null,
                                tint = AccentBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = call.simLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }

                // Recording Status Area — never fake recording
                RecordingStatusPill(
                    recordingStatus = call.recordingStatus,
                    onClick = { showRecordingInfoSheet = true }
                )
            }

            // Center Caller Identity & Duration
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(124.dp)
                ) {
                    if (call.status == CallUiStatus.RINGING || call.status == CallUiStatus.DIALING) {
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(AccentBlue.copy(alpha = 0.18f))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(AccentBlue, Color(0xFF2557C7))
                                )
                            )
                            .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = PhoneNumberUtilsHelper.initialsFor(call.callerName ?: call.number),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = call.callerName ?: call.formattedNumber,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("incall_caller_title")
                )

                if (call.callerName != null) {
                    Text(
                        text = call.formattedNumber,
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono),
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                }

                val statusLine = when (call.status) {
                    CallUiStatus.ACTIVE -> PhoneNumberUtilsHelper.formatCallTimer(elapsedSeconds)
                    CallUiStatus.HOLDING -> "On Hold • ${PhoneNumberUtilsHelper.formatCallTimer(elapsedSeconds)}"
                    else -> call.status.label
                }

                Text(
                    text = statusLine,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = if (call.status == CallUiStatus.ACTIVE) JetBrainsMono else MaterialTheme.typography.titleMedium.fontFamily
                    ),
                    color = if (call.status == CallUiStatus.ACTIVE) Color(0xFF7DD3FC) else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.testTag("incall_status_text")
                )
            }

            // Bottom Controls
            if (call.status == CallUiStatus.RINGING) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(CallRed)
                                .clickable(onClick = onDecline)
                                .testTag("incall_decline_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CallEnd,
                                contentDescription = stringResource(R.string.incall_decline),
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.incall_decline),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(CallGreen)
                                .clickable(onClick = onAnswer)
                                .testTag("incall_answer_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = stringResource(R.string.incall_answer),
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.incall_answer),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            InCallActionButton(
                                icon = if (call.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                label = if (call.isMuted) stringResource(R.string.incall_unmute) else stringResource(R.string.incall_mute),
                                active = call.isMuted,
                                onClick = onToggleMute,
                                testTag = "incall_mute_button"
                            )
                            InCallActionButton(
                                icon = Icons.Rounded.Dialpad,
                                label = stringResource(R.string.incall_keypad),
                                active = showDtmfSheet,
                                onClick = { showDtmfSheet = true },
                                testTag = "incall_keypad_button"
                            )
                            InCallActionButton(
                                icon = when (call.audioRoute) {
                                    AudioRouteOption.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                                    AudioRouteOption.WIRED_HEADSET -> Icons.Rounded.Headset
                                    AudioRouteOption.SPEAKER -> Icons.AutoMirrored.Rounded.VolumeUp
                                    AudioRouteOption.EARPIECE -> Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                label = call.audioRoute.label,
                                active = call.audioRoute != AudioRouteOption.EARPIECE,
                                onClick = {
                                    if (call.supportedRoutes.size > 2) {
                                        showAudioRouteSheet = true
                                    } else {
                                        onToggleSpeaker()
                                    }
                                },
                                testTag = "incall_speaker_button"
                            )
                            if (call.canHold) {
                                InCallActionButton(
                                    icon = if (call.status == CallUiStatus.HOLDING) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                    label = if (call.status == CallUiStatus.HOLDING) stringResource(R.string.incall_resume) else stringResource(R.string.incall_hold),
                                    active = call.status == CallUiStatus.HOLDING,
                                    onClick = onToggleHold,
                                    testTag = "incall_hold_button"
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(CallRed)
                            .clickable(onClick = onEndCall)
                            .testTag("incall_end_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = stringResource(R.string.incall_end),
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }
    }

    if (showDtmfSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDtmfSheet = false },
            containerColor = NavyPrimary,
            contentColor = Color.White
        ) {
            DtmfKeypadSheet(
                onDigit = onDtmfDigit,
                onClose = { showDtmfSheet = false }
            )
        }
    }

    if (showAudioRouteSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAudioRouteSheet = false },
            containerColor = NavyPrimary,
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Select Audio Output",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                call.supportedRoutes.forEach { route ->
                    val selected = route == call.audioRoute
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) AccentBlue else NavySecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSelectAudioRoute(route)
                                showAudioRouteSheet = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = when (route) {
                                    AudioRouteOption.BLUETOOTH -> Icons.Rounded.BluetoothAudio
                                    AudioRouteOption.WIRED_HEADSET -> Icons.Rounded.Headset
                                    AudioRouteOption.SPEAKER -> Icons.AutoMirrored.Rounded.VolumeUp
                                    AudioRouteOption.EARPIECE -> Icons.Rounded.PhoneInTalk
                                },
                                contentDescription = null,
                                tint = Color.White
                            )
                            Text(
                                text = route.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRecordingInfoSheet) {
        ModalBottomSheet(
            onDismissRequest = { showRecordingInfoSheet = false },
            containerColor = NavyPrimary,
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Call Recording Status",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                val statusSnapshot = call.recordingStatus
                when (statusSnapshot.state) {
                    RecordingState.UNAVAILABLE_OS_RESTRICTED, RecordingState.NOT_SUPPORTED -> {
                        Text(
                            text = statusSnapshot.capability?.summary ?: statusSnapshot.diagnosticMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        statusSnapshot.capability?.diagnosticDetails?.forEach { detail ->
                            Text(
                                text = "• $detail",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                    RecordingState.RECORDING -> {
                        Text(
                            text = "Recording active: ${PhoneNumberUtilsHelper.formatCallTimer(statusSnapshot.elapsedSeconds)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                    }
                    RecordingState.AVAILABLE -> {
                        Text(
                            text = "Recording ready (${statusSnapshot.capability?.providerName ?: "Authorized Provider"}).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                    }
                    RecordingState.ERROR -> {
                        Text(
                            text = statusSnapshot.diagnosticMessage.ifBlank { "Recording error occurred." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFFCA5A5)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordingStatusPill(
    recordingStatus: RecordingStatusSnapshot,
    onClick: () -> Unit
) {
    when (recordingStatus.state) {
        RecordingState.RECORDING -> {
            Surface(
                color = CallRed.copy(alpha = 0.25f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onClick)
                    .testTag("incall_recording_active_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FiberManualRecord,
                        contentDescription = "Recording active",
                        tint = CallRed,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "REC • ${PhoneNumberUtilsHelper.formatCallTimer(recordingStatus.elapsedSeconds)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                        color = Color.White
                    )
                }
            }
        }
        RecordingState.UNAVAILABLE_OS_RESTRICTED, RecordingState.NOT_SUPPORTED, RecordingState.ERROR -> {
            Surface(
                color = Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onClick)
                    .testTag("incall_recording_unavailable_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MicOff,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = when (recordingStatus.state) {
                            RecordingState.NOT_SUPPORTED -> "Recording: Not Supported"
                            RecordingState.ERROR -> "Recording: Error"
                            else -> stringResource(R.string.incall_recording_unavailable)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Recording restriction info",
                        tint = AccentBlue,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        RecordingState.AVAILABLE -> Unit
    }
}

@Composable
private fun InCallActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (active) AccentBlue else Color.White.copy(alpha = 0.12f))
                .clickable(onClick = onClick)
                .minimumInteractiveComponentSize()
                .testTag(testTag),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.9f)
        )
    }
}

@Composable
private fun DtmfKeypadSheet(
    onDigit: (Char) -> Unit,
    onClose: () -> Unit
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf('*', '0', '#')
    )
    var entered by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (entered.isEmpty()) "In-Call Keypad" else entered,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                color = Color.White
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close keypad", tint = Color.White)
            }
        }

        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                row.forEach { ch ->
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(NavySecondary)
                            .clickable {
                                entered += ch
                                onDigit(ch)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ch.toString(),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMono, fontSize = 24.sp),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
