package com.example

import com.example.data.PhoneNumberUtilsHelper
import com.example.model.CallDirection
import com.example.model.ContactEntry
import com.example.model.ContactPhone
import com.example.model.RecentCallEntry
import com.example.model.RecentFilter
import com.example.ui.DialerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KuafiDialerUnitTest {

    @Test
    fun `T9 conversion maps contact names accurately`() {
        assertEquals("58234", PhoneNumberUtilsHelper.toT9Digits("Kuafi"))
        assertEquals("223", PhoneNumberUtilsHelper.toT9Digits("Abd"))
    }

    @Test
    fun `duration formatting formats seconds minutes and hours`() {
        assertEquals("0s", PhoneNumberUtilsHelper.formatDuration(0))
        assertEquals("45s", PhoneNumberUtilsHelper.formatDuration(45))
        assertEquals("2m 05s", PhoneNumberUtilsHelper.formatDuration(125))
        assertEquals("02:05", PhoneNumberUtilsHelper.formatCallTimer(125))
        assertEquals("01:01:01", PhoneNumberUtilsHelper.formatCallTimer(3661))
    }

    @Test
    fun `dialer state filters contacts recents and T9 matches`() {
        val alice = ContactEntry(
            id = 1L,
            lookupKey = "k1",
            displayName = "Alice Rahman",
            primaryNumber = "+8801711000001",
            phones = listOf(ContactPhone("+8801711000001", "+8801711000001", "Mobile")),
            isStarred = true
        )
        val bob = ContactEntry(
            id = 2L,
            lookupKey = "k2",
            displayName = "Bob Karim",
            primaryNumber = "+8801811000002",
            phones = listOf(ContactPhone("+8801811000002", "+8801811000002", "Work")),
            isStarred = false
        )

        val state = DialerUiState(
            contacts = listOf(alice, bob),
            dialedNumber = "254", // T9 for ALI
            contactSearchQuery = "Karim",
            recents = listOf(
                RecentCallEntry(1L, "123", "123", "Alice", CallDirection.INCOMING, 1000L, 30L),
                RecentCallEntry(2L, "456", "456", null, CallDirection.MISSED, 2000L, 0L)
            ),
            recentFilter = RecentFilter.MISSED
        )

        assertEquals(listOf(bob), state.filteredContacts)
        assertEquals(listOf(alice), state.favouriteContacts)
        assertEquals(1, state.filteredRecents.size)
        assertEquals(CallDirection.MISSED, state.filteredRecents.first().direction)
        assertTrue(state.t9Suggestions.contains(alice))
    }
}
