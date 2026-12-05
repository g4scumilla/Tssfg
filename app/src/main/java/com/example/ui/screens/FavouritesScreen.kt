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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PhoneNumberUtilsHelper
import com.example.model.ContactEntry
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MonogramAvatar
import com.example.ui.components.PermissionPromptCard
import com.example.ui.theme.LocalKuafiColors

@Composable
fun FavouritesScreen(
    favourites: List<ContactEntry>,
    hasContactsPermission: Boolean,
    isLoading: Boolean,
    onCallClick: (String) -> Unit,
    onContactClick: (ContactEntry) -> Unit,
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
        if (!hasContactsPermission) {
            Spacer(modifier = Modifier.height(8.dp))
            PermissionPromptCard(
                title = stringResource(R.string.perm_contacts_title),
                description = stringResource(R.string.perm_contacts_desc),
                onGrantClick = onGrantPermission,
                onOpenSettingsClick = onOpenAppSettings
            )
            return@Column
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
            favourites.isEmpty() -> {
                EmptyStateView(
                    icon = Icons.Rounded.Star,
                    title = stringResource(R.string.empty_favourites_title),
                    description = stringResource(R.string.empty_favourites_desc)
                )
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(favourites, key = { it.id }) { contact ->
                        FavouriteContactCard(
                            contact = contact,
                            onCallClick = { onCallClick(contact.primaryNumber) },
                            onDetailsClick = { onContactClick(contact) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FavouriteContactCard(
    contact: ContactEntry,
    onCallClick: () -> Unit,
    onDetailsClick: () -> Unit
) {
    val kuafi = LocalKuafiColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onDetailsClick)
            .testTag("favourite_card_${contact.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MonogramAvatar(
                    name = contact.displayName,
                    size = 48.dp,
                    isStarred = true
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(kuafi.accentBlue)
                        .clickable(enabled = contact.primaryNumber.isNotBlank(), onClick = onCallClick)
                        .minimumInteractiveComponentSize()
                        .testTag("favourite_call_${contact.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = "Call ${contact.displayName}",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column {
                Text(
                    text = contact.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = PhoneNumberUtilsHelper.formatForDisplay(contact.primaryNumber),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
