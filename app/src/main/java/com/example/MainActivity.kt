package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ContactEntry
import com.example.model.MainTab
import com.example.model.ThemeMode
import com.example.telecom.CallManager
import com.example.ui.DialerViewModel
import com.example.ui.components.ActiveCallReturnBanner
import com.example.ui.components.DefaultDialerBanner
import com.example.ui.components.SimSelectionBottomSheet
import com.example.ui.incall.InCallActivity
import com.example.ui.screens.CallDetailsBottomSheet
import com.example.ui.screens.ContactDetailsBottomSheet
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.FavouritesScreen
import com.example.ui.screens.KeypadScreen
import com.example.ui.screens.RecentsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.KuafiPhoneTheme
import com.example.ui.theme.LocalKuafiColors

class MainActivity : ComponentActivity() {

    private val viewModel: DialerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDialIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val activeCall by CallManager.activeCall.collectAsStateWithLifecycle()
            val isDark = when (uiState.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            KuafiPhoneTheme(darkTheme = isDark) {
                KuafiPhoneRoot(
                    viewModel = viewModel,
                    activeCall = activeCall
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDialIntent(intent)
    }

    private fun handleDialIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "tel") {
            val number = data.schemeSpecificPart.orEmpty().trim()
            if (number.isNotEmpty()) {
                viewModel.setDialedNumber(number)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KuafiPhoneRoot(
    viewModel: DialerViewModel,
    activeCall: com.example.telecom.ActiveCallUiState?
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val kuafi = LocalKuafiColors.current

    val permissionList = remember {
        buildList {
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.WRITE_CONTACTS)
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(Manifest.permission.ANSWER_PHONE_CALLS)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshAll()
    }

    val defaultDialerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshAll()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAll()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessage()
    }

    fun requestDefaultDialer() {
        val intent = viewModel.createDefaultDialerIntent()
        if (intent != null) {
            defaultDialerLauncher.launch(intent)
        } else {
            viewModel.showMessage("Default dialer selector is unavailable on this device.")
        }
    }

    fun openAppSystemSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        context.startActivity(intent)
    }

    fun openAddContact(prefillNumber: String? = null) {
        val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            if (!prefillNumber.isNullOrBlank()) {
                putExtra(ContactsContract.Intents.Insert.PHONE, prefillNumber)
            }
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            viewModel.showMessage("No Contacts app available to add a contact.")
        }
    }

    fun openEditContact(contact: ContactEntry) {
        val lookupUri = ContactsContract.Contacts.getLookupUri(contact.id, contact.lookupKey)
        val intent = Intent(Intent.ACTION_EDIT).apply {
            setDataAndType(lookupUri, ContactsContract.Contacts.CONTENT_ITEM_TYPE)
            putExtra("finishActivityOnSaveCompleted", true)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            viewModel.showMessage("Unable to open system contact editor.")
        }
    }

    fun openSms(number: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}"))
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            viewModel.showMessage("No messaging app found.")
        }
    }

    fun copyToClipboard(number: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Phone Number", number))
        viewModel.showMessage("Copied $number")
    }

    if (uiState.showSettings) {
        SettingsScreen(
            themeMode = uiState.themeMode,
            isDefaultDialer = uiState.isDefaultDialer,
            permissionStatus = uiState.permissionStatus,
            simAccounts = uiState.simAccounts,
            preferredSimId = uiState.preferredSimId,
            recordingCapability = uiState.recordingCapability,
            onBack = { viewModel.setShowSettings(false) },
            onSelectTheme = { viewModel.setThemeMode(it) },
            onRequestDefaultDialer = { requestDefaultDialer() },
            onSelectPreferredSim = { viewModel.setPreferredSimId(it) },
            onRequestPermissions = { permissionsLauncher.launch(permissionList) },
            onOpenAppSettings = { openAppSystemSettings() }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(kuafi.navyPrimary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Call,
                                    contentDescription = null,
                                    tint = kuafi.accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.setShowSettings(true) },
                            modifier = Modifier.testTag("top_bar_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.cd_settings)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = uiState.activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.title
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = kuafi.accentBlue,
                                    selectedTextColor = kuafi.accentBlue,
                                    indicatorColor = kuafi.accentBlue.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = uiState.activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.title
                                    )
                                },
                                label = { Text(tab.title) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = kuafi.accentBlue,
                                    selectedTextColor = kuafi.accentBlue,
                                    indicatorColor = kuafi.accentBlue.copy(alpha = 0.14f)
                                ),
                                modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (activeCall != null) {
                        ActiveCallReturnBanner(
                            activeCall = activeCall,
                            onReturnToCall = {
                                context.startActivity(
                                    Intent(context, InCallActivity::class.java).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                    }
                                )
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    if (!uiState.isDefaultDialer && !uiState.defaultDialerBannerDismissed) {
                        DefaultDialerBanner(
                            onSetDefault = { requestDefaultDialer() },
                            onDismiss = { viewModel.dismissDefaultDialerBanner() },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (uiState.activeTab) {
                            MainTab.RECENTS -> {
                                RecentsScreen(
                                    recents = uiState.filteredRecents,
                                    selectedFilter = uiState.recentFilter,
                                    hasCallLogPermission = uiState.permissionStatus.readCallLog,
                                    isLoading = uiState.recentsLoading,
                                    onFilterChange = { viewModel.setRecentFilter(it) },
                                    onCallClick = { viewModel.initiateCall(it) },
                                    onRowDetailsClick = { viewModel.openRecentDetails(it) },
                                    onGrantPermission = { permissionsLauncher.launch(permissionList) },
                                    onOpenAppSettings = { openAppSystemSettings() }
                                )
                            }
                            MainTab.CONTACTS -> {
                                ContactsScreen(
                                    contacts = uiState.filteredContacts,
                                    searchQuery = uiState.contactSearchQuery,
                                    hasContactsPermission = uiState.permissionStatus.readContacts,
                                    isLoading = uiState.contactsLoading,
                                    onSearchQueryChange = { viewModel.updateContactSearch(it) },
                                    onContactClick = { viewModel.openContactDetails(it) },
                                    onCallClick = { viewModel.initiateCall(it) },
                                    onAddContactClick = { openAddContact() },
                                    onGrantPermission = { permissionsLauncher.launch(permissionList) },
                                    onOpenAppSettings = { openAppSystemSettings() }
                                )
                            }
                            MainTab.KEYPAD -> {
                                KeypadScreen(
                                    dialedNumber = uiState.dialedNumber,
                                    t9Suggestions = uiState.t9Suggestions,
                                    simAccounts = uiState.simAccounts,
                                    selectedSimId = uiState.selectedKeypadSimId,
                                    onDigitPress = { viewModel.appendDialDigit(it) },
                                    onBackspace = { viewModel.deleteLastDigit() },
                                    onClearAll = { viewModel.clearDialedNumber() },
                                    onCallClick = {
                                        viewModel.initiateCall(
                                            rawNumber = uiState.dialedNumber,
                                            useKeypadSelection = true
                                        )
                                    },
                                    onSelectSuggestion = { contact ->
                                        viewModel.setDialedNumber(contact.primaryNumber)
                                    },
                                    onAddContactClick = { number -> openAddContact(number) },
                                    onCycleSim = { viewModel.cycleKeypadSim() }
                                )
                            }
                            MainTab.FAVOURITES -> {
                                FavouritesScreen(
                                    favourites = uiState.favouriteContacts,
                                    hasContactsPermission = uiState.permissionStatus.readContacts,
                                    isLoading = uiState.contactsLoading,
                                    onCallClick = { viewModel.initiateCall(it) },
                                    onContactClick = { viewModel.openContactDetails(it) },
                                    onGrantPermission = { permissionsLauncher.launch(permissionList) },
                                    onOpenAppSettings = { openAppSystemSettings() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    uiState.pendingSimSelectionNumber?.let { number ->
        SimSelectionBottomSheet(
            number = number,
            sims = uiState.simAccounts,
            onSelectSim = { viewModel.confirmSimSelection(it) },
            onDismiss = { viewModel.dismissSimSelection() }
        )
    }

    uiState.selectedContactForDetails?.let { contact ->
        ContactDetailsBottomSheet(
            contact = contact,
            onCallClick = { viewModel.initiateCall(it) },
            onSendSms = { openSms(it) },
            onCopyNumber = { copyToClipboard(it) },
            onToggleStar = { viewModel.toggleStarred(it) },
            onEditSystemContact = { openEditContact(it) },
            onDismiss = { viewModel.openContactDetails(null) }
        )
    }

    uiState.selectedRecentForDetails?.let { recent ->
        CallDetailsBottomSheet(
            entry = recent,
            onCallBack = { viewModel.initiateCall(it) },
            onSendSms = { openSms(it) },
            onCopyNumber = { copyToClipboard(it) },
            onSaveContact = { openAddContact(it) },
            onDismiss = { viewModel.openRecentDetails(null) }
        )
    }
}

private fun tabIcon(tab: MainTab, selected: Boolean) = when (tab) {
    MainTab.RECENTS -> if (selected) Icons.Rounded.History else Icons.Outlined.History
    MainTab.CONTACTS -> if (selected) Icons.Rounded.Contacts else Icons.Outlined.Contacts
    MainTab.KEYPAD -> if (selected) Icons.Rounded.Dialpad else Icons.Outlined.Dialpad
    MainTab.FAVOURITES -> if (selected) Icons.Rounded.Star else Icons.Outlined.StarOutline
}
