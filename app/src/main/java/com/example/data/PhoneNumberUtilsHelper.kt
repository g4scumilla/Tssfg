package com.example.data

import android.telephony.PhoneNumberUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object PhoneNumberUtilsHelper {

    fun formatForDisplay(rawNumber: String): String {
        if (rawNumber.isBlank()) return ""
        val formatted = PhoneNumberUtils.formatNumber(rawNumber, Locale.getDefault().country)
        return formatted ?: rawNumber
    }

    fun normalizeDigits(input: String): String =
        input.filter { it.isDigit() || it == '+' }

    fun toT9Digits(name: String): String {
        val sb = StringBuilder(name.length)
        for (ch in name.lowercase(Locale.ROOT)) {
            val digit = when (ch) {
                'a', 'b', 'c' -> '2'
                'd', 'e', 'f' -> '3'
                'g', 'h', 'i' -> '4'
                'j', 'k', 'l' -> '5'
                'm', 'n', 'o' -> '6'
                'p', 'q', 'r', 's' -> '7'
                't', 'u', 'v' -> '8'
                'w', 'x', 'y', 'z' -> '9'
                in '0'..'9' -> ch
                else -> null
            }
            if (digit != null) sb.append(digit)
        }
        return sb.toString()
    }

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return "0s"
        val hours = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return when {
            hours > 0 -> String.format(Locale.US, "%dh %02dm %02ds", hours, mins, secs)
            mins > 0 -> String.format(Locale.US, "%dm %02ds", mins, secs)
            else -> String.format(Locale.US, "%ds", secs)
        }
    }

    fun formatCallTimer(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatRelativeTimestamp(timestampMillis: Long): String {
        if (timestampMillis <= 0L) return ""
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        return when {
            now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR) -> {
                "Today, ${timeFormat.format(Date(timestampMillis))}"
            }
            now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - then.get(Calendar.DAY_OF_YEAR) == 1 -> {
                "Yesterday, ${timeFormat.format(Date(timestampMillis))}"
            }
            now.get(Calendar.YEAR) == then.get(Calendar.YEAR) -> {
                SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(timestampMillis))
            }
            else -> {
                SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestampMillis))
            }
        }
    }

    fun formatExactTimestamp(timestampMillis: Long): String {
        if (timestampMillis <= 0L) return "Unknown"
        return SimpleDateFormat("EEE, MMM d, yyyy • h:mm:ss a", Locale.getDefault())
            .format(Date(timestampMillis))
    }

    fun initialsFor(name: String?): String {
        val clean = name?.trim().orEmpty()
        if (clean.isEmpty()) return "#"
        val parts = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 && parts[0].first().isLetter() -> parts[0].first().uppercaseChar().toString()
            else -> "#"
        }
    }
}
