package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Voicemail
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PhoneNumberUtilsHelper
import com.example.model.CallDirection
import com.example.model.RecentCallEntry
import com.example.model.RecentFilter
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MonogramAvatar
import com.example.ui.components.PermissionPromptCard
import com.example.ui.theme.LocalKuafiColors

@Composable
fun RecentsScreen(
    recents: List<RecentCallEntry>,
    selectedFilter: RecentFilter,
    hasCallLogPermission: Boolean,
    isLoading: Boolean,
    onFilterChange: (RecentFilter) -> Unit,
    onCallClick: (String) -> Unit,
    onRowDetailsClick: (RecentCallEntry) -> Unit,
    onGrantPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val kuafi = LocalKuafiColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        if (!hasCallLogPermission) {
            Spacer(modifier = Modifier.height(8.dp))
            PermissionPromptCard(
                title = stringResource(R.string.perm_call_log_title),
                description = stringResource(R.string.perm_call_log_desc),
                onGrantClick = onGrantPermission,
                onOpenSettingsClick = onOpenAppSettings
            )
            return@Column
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(RecentFilter.entries) { filter ->
                val selected = filter == selectedFilter
                FilterChip(
                    selected = selected,
                    onClick = { onFilterChange(filter) },
                    label = { Text(filter.label) },
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = kuafi.navyPrimary,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("recent_filter_${filter.name.lowercase()}")
                )
            }
        }

        when {
            isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = kuafi.accentBlue)
                }
            }
            recents.isEmpty() -> {
                EmptyStateView(
                    icon = Icons.Rounded.History,
                    title = stringResource(R.string.empty_recents_title),
                    description = stringResource(R.string.empty_recents_desc)
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(recents, key = { it.id }) { entry ->
                        RecentCallCard(
                            entry = entry,
                            onCallClick = { onCallClick(entry.number) },
                            onDetailsClick = { onRowDetailsClick(entry) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentCallCard(
    entry: RecentCallEntry,
    onCallClick: () -> Unit,
    onDetailsClick: () -> Unit
) {
    val kuafi = LocalKuafiColors.current
    val (dirIcon, dirColor, dirLabel) = directionStyle(entry.direction)
    val title = entry.cachedName ?: entry.formattedNumber

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onDetailsClick)
            .testTag("recent_item_${entry.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MonogramAvatar(
                name = entry.cachedName,
                size = 44.dp,
                accentOverride = if (entry.direction == CallDirection.MISSED) kuafi.missedRed else null
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (entry.direction == CallDirection.MISSED) kuafi.missedRed else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = dirIcon,
                        contentDescription = dirLabel,
                        tint = dirColor,
                        modifier = Modifier.size(14.dp)
                    )
                    val durationPart = if (entry.durationSeconds > 0) {
                        " • ${PhoneNumberUtilsHelper.formatDuration(entry.durationSeconds)}"
                    } else ""
                    Text(
                        text = "${PhoneNumberUtilsHelper.formatRelativeTimestamp(entry.timestampMillis)}$durationPart",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!entry.simLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = entry.simLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onDetailsClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("recent_info_${entry.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "Call details",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(kuafi.accentBlue.copy(alpha = 0.14f))
                    .clickable(enabled = entry.number.isNotBlank(), onClick = onCallClick)
                    .minimumInteractiveComponentSize()
                    .testTag("recent_call_${entry.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = "Call back $title",
                    tint = kuafi.accentBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallDetailsBottomSheet(
    entry: RecentCallEntry,
    onCallBack: (String) -> Unit,
    onSendSms: (String) -> Unit,
    onCopyNumber: (String) -> Unit,
    onSaveContact: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val kuafi = LocalKuafiColors.current
    val (dirIcon, dirColor, dirLabel) = directionStyle(entry.direction)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MonogramAvatar(name = entry.cachedName, size = 56.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.cachedName ?: entry.formattedNumber,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (entry.cachedName != null) {
                        Text(
                            text = entry.formattedNumber,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(dirIcon, contentDescription = null, tint = dirColor, modifier = Modifier.size(18.dp))
                        Text(
                            text = dirLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = dirColor
                        )
                        if (!entry.simLabel.isNullOrBlank()) {
                            Text(
                                text = "• ${entry.simLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = PhoneNumberUtilsHelper.formatExactTimestamp(entry.timestampMillis),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (entry.durationSeconds > 0) {
                            "Duration: ${PhoneNumberUtilsHelper.formatDuration(entry.durationSeconds)}"
                        } else {
                            "Not connected"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (entry.number.isNotBlank()) {
                Button(
                    onClick = {
                        onDismiss()
                        onCallBack(entry.number)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = kuafi.accentBlue,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("call_detail_call_button")
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Call Back")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSendSms(entry.number) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Message, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Message")
                    }
                    OutlinedButton(
                        onClick = { onCopyNumber(entry.number) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy")
                    }
                }

                if (entry.cachedName == null) {
                    OutlinedButton(
                        onClick = { onSaveContact(entry.number) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save to Contacts")
                    }
                }
            }
        }
    }
}

@Composable
private fun directionStyle(direction: CallDirection): Triple<ImageVector, Color, String> {
    val kuafi = LocalKuafiColors.current
    return when (direction) {
        CallDirection.INCOMING -> Triple(Icons.AutoMirrored.Rounded.CallReceived, kuafi.incomingGreen, "Incoming Call")
        CallDirection.OUTGOING -> Triple(Icons.AutoMirrored.Rounded.CallMade, kuafi.outgoingBlue, "Outgoing Call")
        CallDirection.MISSED -> Triple(Icons.AutoMirrored.Rounded.CallMissed, kuafi.missedRed, "Missed Call")
        CallDirection.REJECTED -> Triple(Icons.Rounded.Block, kuafi.missedRed, "Declined Call")
        CallDirection.BLOCKED -> Triple(Icons.Rounded.Block, kuafi.missedRed, "Blocked Call")
        CallDirection.VOICEMAIL -> Triple(Icons.Rounded.Voicemail, kuafi.accentBlue, "Voicemail")
        CallDirection.UNKNOWN -> Triple(Icons.Rounded.Call, MaterialTheme.colorScheme.onSurfaceVariant, "Call")
    }
}
