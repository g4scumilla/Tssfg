package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.model.PermissionStatus
import com.example.model.SimAccount
import com.example.model.ThemeMode
import com.kuafi.callrecording.api.RecordingCapability
import com.kuafi.callrecording.api.RecordingState
import com.example.ui.theme.LocalKuafiColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    isDefaultDialer: Boolean,
    permissionStatus: PermissionStatus,
    simAccounts: List<SimAccount>,
    preferredSimId: String?,
    recordingCapability: RecordingCapability?,
    onBack: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onRequestDefaultDialer: () -> Unit,
    onSelectPreferredSim: (String?) -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val kuafi = LocalKuafiColors.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Default Dialer Role
                item {
                    SettingsSectionCard(
                        icon = Icons.Rounded.PhoneAndroid,
                        title = stringResource(R.string.settings_dialer_role)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isDefaultDialer) {
                                        stringResource(R.string.default_dialer_active)
                                    } else {
                                        stringResource(R.string.default_dialer_inactive)
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isDefaultDialer) kuafi.incomingGreen else kuafi.warningAmber
                                )
                                Text(
                                    text = if (isDefaultDialer) {
                                        "Kuafi Phone handles incoming & outgoing SIM calls."
                                    } else {
                                        "Set Kuafi Phone as your default phone app to handle incoming calls."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isDefaultDialer) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Default dialer active",
                                    tint = kuafi.incomingGreen
                                )
                            }
                        }
                        if (!isDefaultDialer) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onRequestDefaultDialer,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = kuafi.accentBlue,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_set_default_dialer_button")
                            ) {
                                Text("Set as Default Phone App")
                            }
                        }
                    }
                }

                // 2. Theme Selection
                item {
                    SettingsSectionCard(
                        icon = Icons.Rounded.Palette,
                        title = stringResource(R.string.settings_appearance)
                    ) {
                        Text(
                            text = "Theme Mode",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = themeMode == mode,
                                    onClick = { onSelectTheme(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = ThemeMode.entries.size
                                    ),
                                    modifier = Modifier.testTag("theme_option_${mode.name.lowercase()}")
                                ) {
                                    Text(mode.label)
                                }
                            }
                        }
                    }
                }

                // 3. SIM Preferences
                item {
                    SettingsSectionCard(
                        icon = Icons.Rounded.SimCard,
                        title = stringResource(R.string.settings_sim_prefs)
                    ) {
                        if (!permissionStatus.readPhoneState) {
                            Text(
                                text = "Grant Phone State permission to inspect SIM cards and choose your preferred SIM.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else if (simAccounts.isEmpty()) {
                            Text(
                                text = "No active SIM phone accounts detected on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Outgoing Call SIM",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            SimChoiceRow(
                                label = stringResource(R.string.sim_ask_every_time),
                                subtitle = if (simAccounts.size > 1) "Prompt when placing calls" else "Uses single active SIM",
                                selected = preferredSimId == null,
                                onClick = { onSelectPreferredSim(null) }
                            )
                            simAccounts.forEach { sim ->
                                SimChoiceRow(
                                    label = "${sim.label} • ${sim.carrierName}",
                                    subtitle = sim.phoneNumber ?: "Slot ${sim.slotIndex}",
                                    selected = preferredSimId == sim.id,
                                    onClick = { onSelectPreferredSim(sim.id) }
                                )
                            }
                        }
                    }
                }

                // 4. Permissions Status
                item {
                    SettingsSectionCard(
                        icon = Icons.Rounded.Security,
                        title = stringResource(R.string.settings_permissions)
                    ) {
                        PermissionStatusRow("Place Phone Calls (CALL_PHONE)", permissionStatus.callPhone)
                        PermissionStatusRow("Read Contacts (READ_CONTACTS)", permissionStatus.readContacts)
                        PermissionStatusRow("Edit Starred Contacts (WRITE_CONTACTS)", permissionStatus.writeContacts)
                        PermissionStatusRow("Read Call History (READ_CALL_LOG)", permissionStatus.readCallLog)
                        PermissionStatusRow("SIM & Phone State (READ_PHONE_STATE)", permissionStatus.readPhoneState)
                        PermissionStatusRow("Answer Calls (ANSWER_PHONE_CALLS)", permissionStatus.answerPhoneCalls)
                        PermissionStatusRow("Notifications (POST_NOTIFICATIONS)", permissionStatus.postNotifications)

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!permissionStatus.allCoreGranted) {
                                Button(
                                    onClick = onRequestPermissions,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = kuafi.accentBlue,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_grant_permissions")
                                ) {
                                    Text("Grant Missing")
                                }
                            }
                            OutlinedButton(
                                onClick = onOpenAppSettings,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_open_android_settings")
                            ) {
                                Text("System Settings")
                            }
                        }
                    }
                }

                // 5. Call Recording Compatibility (Vivo Y300 5G Audit)
                item {
                    SettingsSectionCard(
                        icon = Icons.Rounded.MicOff,
                        title = stringResource(R.string.settings_recording_audit)
                    ) {
                        if (recordingCapability != null) {
                            val available = recordingCapability.state == RecordingState.AVAILABLE
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (available) {
                                    kuafi.incomingGreen.copy(alpha = 0.12f)
                                } else {
                                    kuafi.warningAmber.copy(alpha = 0.14f)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (available) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = if (available) kuafi.incomingGreen else kuafi.warningAmber
                                    )
                                    Text(
                                        text = when (recordingCapability.state) {
                                            RecordingState.AVAILABLE -> "Available (System Privileged)"
                                            RecordingState.UNAVAILABLE_OS_RESTRICTED -> "Unavailable (OS Restricted)"
                                            RecordingState.NOT_SUPPORTED -> "Not Supported on Hardware"
                                            RecordingState.RECORDING -> "Recording Active"
                                            RecordingState.ERROR -> "Diagnostic Error"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            KeyValueRow("Provider", recordingCapability.providerName)
                            KeyValueRow("Device", "${recordingCapability.deviceManufacturer} ${recordingCapability.deviceModel}")
                            KeyValueRow("Android OS", "Android ${recordingCapability.androidVersion} (API ${recordingCapability.apiLevel})")
                            KeyValueRow("System App", if (recordingCapability.isSystemPrivilegedApp) "Yes" else "No (Third-Party APK)")
                            KeyValueRow(
                                "CAPTURE_AUDIO_OUTPUT",
                                if (recordingCapability.hasCaptureAudioOutputPermission) "Granted" else "Restricted to System"
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = recordingCapability.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            recordingCapability.diagnosticDetails.forEach { detail ->
                                Text(
                                    text = "• $detail",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                // 6. About & Privacy
                item {
                    SettingsSectionCard(
                        icon = Icons.Rounded.Info,
                        title = stringResource(R.string.settings_about)
                    ) {
                        KeyValueRow("App Name", stringResource(R.string.app_name))
                        KeyValueRow("Developer", stringResource(R.string.developer_name))
                        KeyValueRow("Package ID", BuildConfig.APPLICATION_ID)
                        KeyValueRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Text(
                            text = "Privacy Commitment",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Kuafi Phone operates 100% locally on your device. It contains no Firebase, cloud backend, advertisements, analytics, or tracking SDKs. Contacts, call history, and SIM calls are handled strictly through official Android system providers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    val kuafi = LocalKuafiColors.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(kuafi.accentBlue.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = kuafi.accentBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SimChoiceRow(
    label: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val kuafi = LocalKuafiColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .minimumInteractiveComponentSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (selected) kuafi.accentBlue else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(text = label, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionStatusRow(
    name: String,
    granted: Boolean
) {
    val kuafi = LocalKuafiColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (granted) kuafi.incomingGreen.copy(alpha = 0.14f) else kuafi.warningAmber.copy(alpha = 0.16f)
        ) {
            Text(
                text = if (granted) stringResource(R.string.perm_granted) else stringResource(R.string.perm_denied),
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) kuafi.incomingGreen else kuafi.warningAmber,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun KeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
