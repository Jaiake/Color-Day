package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure, API-24-compatible timezone and daily-routine clock helpers.
 * Computes the effective family day key (YYYY-MM-DD) relative to the configured reset hour & minute.
 */
object DailyRoutineClock {

    val COMMON_TIME_ZONES: List<Pair<String, String>> = listOf(
        "America/Los_Angeles" to "Pacific Time (Los Angeles)",
        "America/Denver" to "Mountain Time (Denver)",
        "America/Chicago" to "Central Time (Chicago)",
        "America/New_York" to "Eastern Time (New York)",
        "America/Anchorage" to "Alaska Time",
        "Pacific/Honolulu" to "Hawaii Time",
        "Europe/London" to "United Kingdom (London)",
        "Europe/Paris" to "Central Europe (Paris)",
        "Asia/Tokyo" to "Japan (Tokyo)",
        "Australia/Sydney" to "Australia (Sydney)",
        "UTC" to "UTC",
    )

    fun safeTimeZone(timeZoneId: String?): TimeZone {
        if (timeZoneId.isNullOrBlank()) return TimeZone.getDefault()
        val tz = TimeZone.getTimeZone(timeZoneId)
        return if (tz.id == "GMT" && timeZoneId != "GMT" && timeZoneId != "UTC") {
            TimeZone.getDefault()
        } else {
            tz
        }
    }

    /**
     * Computes the active family day key (YYYY-MM-DD).
     * Before the configured reset time (e.g., 5:00 AM), the family is still on the previous day's chart.
     */
    fun effectiveDayKey(
        nowMillis: Long,
        timeZoneId: String,
        resetHour: Int,
        resetMinute: Int,
    ): String {
        val tz = safeTimeZone(timeZoneId)
        val cal = Calendar.getInstance(tz, Locale.US).apply {
            timeInMillis = nowMillis
        }
        val currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val resetMinutes = resetHour.coerceIn(0, 23) * 60 + resetMinute.coerceIn(0, 59)
        if (currentMinutes < resetMinutes) {
            cal.add(Calendar.DAY_OF_MONTH, -1)
        }
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = tz
        }
        return sdf.format(Date(cal.timeInMillis))
    }

    fun localHourOfDay(nowMillis: Long, timeZoneId: String): Int {
        val tz = safeTimeZone(timeZoneId)
        val cal = Calendar.getInstance(tz, Locale.US).apply {
            timeInMillis = nowMillis
        }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun shouldTriggerAutoReset(
        family: Family,
        nowMillis: Long,
    ): Boolean {
        if (!family.autoResetEnabled) return false
        val targetDay = effectiveDayKey(
            nowMillis = nowMillis,
            timeZoneId = family.timeZoneId,
            resetHour = family.resetHour.toInt(),
            resetMinute = family.resetMinute.toInt(),
        )
        return family.currentDayKey.isNotBlank() && family.currentDayKey < targetDay
    }

    fun formatResetTime(hour: Int, minute: Int): String {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        val amPm = if (h < 12) "AM" else "PM"
        val displayHour = when {
            h == 0 -> 12
            h > 12 -> h - 12
            else -> h
        }
        return String.format(Locale.US, "%d:%02d %s", displayHour, m, amPm)
    }

    fun recentDayKeys(
        todayDayKey: String,
        daysCount: Int,
        timeZoneId: String,
    ): List<String> {
        val tz = safeTimeZone(timeZoneId)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
        val baseDate = runCatching { sdf.parse(todayDayKey) }.getOrNull() ?: Date()
        val cal = Calendar.getInstance(tz, Locale.US).apply { time = baseDate }
        val result = mutableListOf<String>()
        for (i in 0 until daysCount) {
            result.add(sdf.format(cal.time))
            cal.add(Calendar.DAY_OF_MONTH, -1)
        }
        return result.reversed()
    }
}
