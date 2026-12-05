package com.example.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.KuafiPhoneApp
import com.example.data.DialerRepository
import com.example.data.PhoneNumberUtilsHelper
import com.example.model.CallDirection
import com.example.model.CallPlacementResult
import com.example.model.ContactEntry
import com.example.model.MainTab
import com.example.model.PermissionStatus
import com.example.model.RecentCallEntry
import com.example.model.RecentFilter
import com.example.model.SimAccount
import com.example.model.ThemeMode
import com.example.telecom.CallManager
import com.kuafi.callrecording.api.RecordingCapability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DialerUiState(
    val activeTab: MainTab = MainTab.KEYPAD,
    val showSettings: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val preferredSimId: String? = null,
    val selectedKeypadSimId: String? = null,
    val isDefaultDialer: Boolean = false,
    val defaultDialerBannerDismissed: Boolean = false,
    val permissionStatus: PermissionStatus = PermissionStatus(),
    val simAccounts: List<SimAccount> = emptyList(),
    val dialedNumber: String = "",
    val contacts: List<ContactEntry> = emptyList(),
    val contactsLoading: Boolean = false,
    val contactSearchQuery: String = "",
    val recents: List<RecentCallEntry> = emptyList(),
    val recentsLoading: Boolean = false,
    val recentFilter: RecentFilter = RecentFilter.ALL,
    val pendingSimSelectionNumber: String? = null,
    val selectedContactForDetails: ContactEntry? = null,
    val selectedRecentForDetails: RecentCallEntry? = null,
    val snackbarMessage: String? = null,
    val recordingCapability: RecordingCapability? = null
) {
    val filteredContacts: List<ContactEntry>
        get() {
            val q = contactSearchQuery.trim()
            if (q.isEmpty()) return contacts
            val digitsQ = PhoneNumberUtilsHelper.normalizeDigits(q)
            return contacts.filter { entry ->
                entry.displayName.contains(q, ignoreCase = true) ||
                    entry.phones.any { phone ->
                        phone.number.contains(q, ignoreCase = true) ||
                            (digitsQ.isNotEmpty() && phone.normalizedNumber.contains(digitsQ))
                    }
            }
        }

    val favouriteContacts: List<ContactEntry>
        get() = contacts.filter { it.isStarred }

    val filteredRecents: List<RecentCallEntry>
        get() = when (recentFilter) {
            RecentFilter.ALL -> recents
            RecentFilter.MISSED -> recents.filter {
                it.direction == CallDirection.MISSED || it.direction == CallDirection.REJECTED
            }
            RecentFilter.INCOMING -> recents.filter { it.direction == CallDirection.INCOMING }
            RecentFilter.OUTGOING -> recents.filter { it.direction == CallDirection.OUTGOING }
        }

    val t9Suggestions: List<ContactEntry>
        get() {
            val digits = PhoneNumberUtilsHelper.normalizeDigits(dialedNumber)
            if (digits.length < 2) return emptyList()
            return contacts.filter { contact ->
                val nameT9 = PhoneNumberUtilsHelper.toT9Digits(contact.displayName)
                nameT9.contains(digits) || contact.phones.any {
                    it.normalizedNumber.contains(digits)
                }
            }.take(4)
        }
}

class DialerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as KuafiPhoneApp
    private val repository = DialerRepository(application)
    private val preferences = app.preferencesRepository

    private val _uiState = MutableStateFlow(
        DialerUiState(
            recordingCapability = CallManager.inspectRecordingCapability(application)
        )
    )
    val uiState: StateFlow<DialerUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
        viewModelScope.launch {
            preferences.preferredSimId.collect { simId ->
                _uiState.update { state ->
                    state.copy(
                        preferredSimId = simId,
                        selectedKeypadSimId = state.selectedKeypadSimId ?: simId
                    )
                }
            }
        }
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            val permissions = repository.checkPermissions()
            val isDefault = repository.isDefaultDialer()
            val capability = CallManager.inspectRecordingCapability(app)

            _uiState.update {
                it.copy(
                    permissionStatus = permissions,
                    isDefaultDialer = isDefault,
                    recordingCapability = capability
                )
            }

            val sims = if (permissions.readPhoneState) repository.loadSimAccounts() else emptyList()
            _uiState.update { it.copy(simAccounts = sims) }

            if (permissions.readContacts) {
                _uiState.update { it.copy(contactsLoading = true) }
                val contacts = repository.loadContacts()
                _uiState.update { state ->
                    val updatedSelected = state.selectedContactForDetails?.let { sel ->
                        contacts.firstOrNull { it.id == sel.id }
                    }
                    state.copy(
                        contacts = contacts,
                        contactsLoading = false,
                        selectedContactForDetails = updatedSelected
                    )
                }
            } else {
                _uiState.update { it.copy(contacts = emptyList(), contactsLoading = false) }
            }

            if (permissions.readCallLog) {
                _uiState.update { it.copy(recentsLoading = true) }
                val recents = repository.loadRecentCalls(sims)
                _uiState.update { it.copy(recents = recents, recentsLoading = false) }
            } else {
                _uiState.update { it.copy(recents = emptyList(), recentsLoading = false) }
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab, showSettings = false) }
    }

    fun setShowSettings(show: Boolean) {
        if (show) {
            refreshAll()
        }
        _uiState.update { it.copy(showSettings = show) }
    }

    fun dismissDefaultDialerBanner() {
        _uiState.update { it.copy(defaultDialerBannerDismissed = true) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun setPreferredSimId(simId: String?) {
        viewModelScope.launch {
            preferences.setPreferredSimId(simId)
            _uiState.update { it.copy(selectedKeypadSimId = simId) }
        }
    }

    fun cycleKeypadSim() {
        val sims = _uiState.value.simAccounts
        if (sims.size <= 1) return
        val currentId = _uiState.value.selectedKeypadSimId
        val nextId = if (currentId == null) {
            sims.first().id
        } else {
            val idx = sims.indexOfFirst { it.id == currentId }
            if (idx == -1 || idx + 1 >= sims.size) null else sims[idx + 1].id
        }
        _uiState.update { it.copy(selectedKeypadSimId = nextId) }
    }

    fun appendDialDigit(digit: String) {
        _uiState.update { state ->
            if (state.dialedNumber.length >= 24) state
            else state.copy(dialedNumber = state.dialedNumber + digit)
        }
    }

    fun setDialedNumber(number: String) {
        _uiState.update {
            it.copy(
                dialedNumber = number.take(24),
                activeTab = MainTab.KEYPAD,
                showSettings = false
            )
        }
    }

    fun deleteLastDigit() {
        _uiState.update { state ->
            if (state.dialedNumber.isEmpty()) state
            else state.copy(dialedNumber = state.dialedNumber.dropLast(1))
        }
    }

    fun clearDialedNumber() {
        _uiState.update { it.copy(dialedNumber = "") }
    }

    fun updateContactSearch(query: String) {
        _uiState.update { it.copy(contactSearchQuery = query) }
    }

    fun setRecentFilter(filter: RecentFilter) {
        _uiState.update { it.copy(recentFilter = filter) }
    }

    fun openContactDetails(contact: ContactEntry?) {
        _uiState.update { it.copy(selectedContactForDetails = contact) }
    }

    fun openRecentDetails(recent: RecentCallEntry?) {
        _uiState.update { it.copy(selectedRecentForDetails = recent) }
    }

    fun toggleStarred(contact: ContactEntry) {
        if (!_uiState.value.permissionStatus.writeContacts) {
            showMessage("Contacts write permission is needed to update favourites.")
            return
        }
        viewModelScope.launch {
            val next = !contact.isStarred
            val success = repository.toggleContactStarred(contact.id, next)
            if (success) {
                refreshAll()
                showMessage(if (next) "Added ${contact.displayName} to Favourites" else "Removed from Favourites")
            } else {
                showMessage("Could not update favourite status for this contact.")
            }
        }
    }

    fun initiateCall(rawNumber: String, explicitSim: SimAccount? = null, useKeypadSelection: Boolean = false) {
        val number = rawNumber.trim()
        if (number.isEmpty()) {
            showMessage("Enter a phone number to call.")
            return
        }

        val state = _uiState.value
        val sims = state.simAccounts

        if (explicitSim != null) {
            executeCall(number, explicitSim)
            return
        }

        if (sims.size > 1) {
            val chosenId = if (useKeypadSelection) state.selectedKeypadSimId else state.preferredSimId
            val chosenSim = chosenId?.let { id -> sims.firstOrNull { it.id == id } }
            if (chosenSim != null) {
                executeCall(number, chosenSim)
            } else {
                _uiState.update { it.copy(pendingSimSelectionNumber = number) }
            }
            return
        }

        executeCall(number, sims.firstOrNull())
    }

    fun dismissSimSelection() {
        _uiState.update { it.copy(pendingSimSelectionNumber = null) }
    }

    fun confirmSimSelection(sim: SimAccount) {
        val number = _uiState.value.pendingSimSelectionNumber ?: return
        _uiState.update { it.copy(pendingSimSelectionNumber = null) }
        executeCall(number, sim)
    }

    private fun executeCall(number: String, sim: SimAccount?) {
        when (val result = CallManager.placeOutgoingCall(app, number, sim?.accountHandle)) {
            is CallPlacementResult.Placed -> Unit
            is CallPlacementResult.OpenedSystemDialer -> showMessage(result.reason)
            is CallPlacementResult.Failed -> showMessage(result.message)
            is CallPlacementResult.RequiresSimSelection -> {
                _uiState.update { it.copy(pendingSimSelectionNumber = number) }
            }
        }
    }

    fun createDefaultDialerIntent(): Intent? = repository.createDefaultDialerRequestIntent()

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
