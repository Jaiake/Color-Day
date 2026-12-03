package com.example

import com.example.model.BehaviorEvent
import com.example.model.CategoryPolarity
import com.example.model.ChartColor
import com.example.model.DailyRoutineClock
import com.example.model.EventType
import com.example.model.Family
import com.example.model.InsightsEngine
import com.example.model.TimeOfDayBucket
import com.example.security.InviteCodeGenerator
import com.example.security.PinSecurityHelper
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class MyColorDayDomainTest {

    @Test
    fun `chart colors preserve exact top-to-bottom order and safe clip movement`() {
        assertEquals(
            listOf(ChartColor.PINK, ChartColor.PURPLE, ChartColor.GREEN, ChartColor.YELLOW, ChartColor.RED),
            ChartColor.ORDERED_TOP_TO_BOTTOM,
        )
        assertEquals(ChartColor.PURPLE, ChartColor.GREEN.clipUp())
        assertEquals(ChartColor.PINK, ChartColor.PURPLE.clipUp())
        assertEquals(ChartColor.PINK, ChartColor.PINK.clipUp()) // Ceiling clamp
        assertEquals(ChartColor.YELLOW, ChartColor.GREEN.clipDown())
        assertEquals(ChartColor.RED, ChartColor.YELLOW.clipDown())
        assertEquals(ChartColor.RED, ChartColor.RED.clipDown()) // Floor clamp

        // Customizing labels never alters color ordering
        val customFamily = Family(
            colorLabels = mapOf(
                "PINK" to "Superstar",
                "PURPLE" to "Awesome Choices",
                "GREEN" to "Ready to Grow",
                "YELLOW" to "Pause & Breathe",
                "RED" to "Cozy Reset",
            )
        )
        assertEquals("Superstar", customFamily.labelFor(ChartColor.PINK))
        assertEquals("Cozy Reset", customFamily.labelFor(ChartColor.RED))
        assertEquals(0, ChartColor.PINK.orderIndex)
        assertEquals(4, ChartColor.RED.orderIndex)
    }

    @Test
    fun `daily routine clock respects configured timezone and custom reset hour`() {
        val tz = TimeZone.getTimeZone("America/Los_Angeles")
        val beforeReset = Calendar.getInstance(tz, Locale.US).apply {
            set(2026, Calendar.DECEMBER, 4, 4, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val afterReset = Calendar.getInstance(tz, Locale.US).apply {
            set(2026, Calendar.DECEMBER, 4, 5, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // At 4:30 AM with 5:00 AM reset time, effective day is still 2026-12-03
        assertEquals(
            "2026-12-03",
            DailyRoutineClock.effectiveDayKey(beforeReset.timeInMillis, "America/Los_Angeles", 5, 0),
        )
        // At 5:15 AM, effective day advances to 2026-12-04
        assertEquals(
            "2026-12-04",
            DailyRoutineClock.effectiveDayKey(afterReset.timeInMillis, "America/Los_Angeles", 5, 0),
        )

        val autoFamily = Family(
            currentDayKey = "2026-12-03",
            timeZoneId = "America/Los_Angeles",
            autoResetEnabled = true,
            resetHour = 5,
            resetMinute = 0,
        )
        assertFalse(DailyRoutineClock.shouldTriggerAutoReset(autoFamily, beforeReset.timeInMillis))
        assertTrue(DailyRoutineClock.shouldTriggerAutoReset(autoFamily, afterReset.timeInMillis))

        // Disabled auto-reset never triggers automatically
        val manualFamily = autoFamily.copy(autoResetEnabled = false)
        assertFalse(DailyRoutineClock.shouldTriggerAutoReset(manualFamily, afterReset.timeInMillis))
    }

    @Test
    fun `insights engine distinguishes unrecorded days, excludes undone events, and tracks recoveries and CSV`() {
        val family = Family(
            childName = "Aria",
            currentDayKey = "2026-12-03",
            timeZoneId = "America/Los_Angeles",
        )
        val events = listOf(
            BehaviorEvent(
                id = "e1",
                dayKey = "2026-12-03",
                eventType = EventType.CLIP_DOWN.name,
                previousColor = ChartColor.GREEN.name,
                newColor = ChartColor.YELLOW.name,
                caregiverName = "Mom",
                category = "Difficulty with transitions",
                categoryPolarity = CategoryPolarity.SUPPORT.name,
                hourOfDay = 16,
                createdAt = Timestamp(Date(1796340000000L)),
            ),
            BehaviorEvent(
                id = "e2",
                dayKey = "2026-12-03",
                eventType = EventType.REGULATION_STRATEGY.name,
                previousColor = ChartColor.YELLOW.name,
                newColor = ChartColor.GREEN.name,
                caregiverName = "Dad",
                category = "Recovering after a difficult moment",
                categoryPolarity = CategoryPolarity.RECOVERY.name,
                strategyUsed = "Practice slow breathing",
                recoveryEvent = true,
                hourOfDay = 16,
                createdAt = Timestamp(Date(1796340600000L)),
            ),
            BehaviorEvent(
                id = "e3_undone",
                dayKey = "2026-12-03",
                eventType = EventType.CLIP_DOWN.name,
                previousColor = ChartColor.GREEN.name,
                newColor = ChartColor.RED.name,
                caregiverName = "Mom",
                category = "Frustration",
                categoryPolarity = CategoryPolarity.SUPPORT.name,
                undone = true,
                hourOfDay = 17,
                createdAt = Timestamp(Date(1796341200000L)),
            ),
        )

        val insights = InsightsEngine.computePeriodInsights(
            events = events,
            todayDayKey = "2026-12-03",
            periodDays = 7,
            timeZoneId = "America/Los_Angeles",
        )

        assertEquals(7, insights.totalDaysInPeriod)
        assertEquals(1, insights.recordedDaysCount)
        assertEquals(6, insights.unrecordedDaysCount)
        assertEquals(1, insights.recoveryEventsCount)
        assertEquals(1, insights.strategyEventsCount)
        assertEquals(1, insights.transitionDifficultyCount)
        // Undone event e3_undone must NOT inflate support count
        assertEquals(1, insights.supportEventsCount)

        val unrecordedDay = insights.daySummaries.first { it.dayKey == "2026-12-02" }
        assertFalse(unrecordedDay.recorded)
        assertNull(unrecordedDay.endingColor)

        val afternoonBucket = insights.timeOfDayPatterns.first { it.bucket == TimeOfDayBucket.AFTERNOON }
        assertEquals(1, afternoonBucket.recoveryCount)
        assertEquals(1, afternoonBucket.supportCount)

        val csv = InsightsEngine.exportEventsToCsv(family, events)
        assertTrue(csv.contains("Practice slow breathing"))
        assertTrue(csv.contains("Difficulty with transitions"))
    }

    @Test
    fun `parental PIN hashing uses unique salts and verifies accurately`() {
        val hash1 = PinSecurityHelper.hashPin("2468")
        val hash2 = PinSecurityHelper.hashPin("2468")

        assertNotEquals(hash1.saltBase64, hash2.saltBase64)
        assertNotEquals(hash1.hashBase64, hash2.hashBase64)
        assertTrue(PinSecurityHelper.verifyPin("2468", hash1.hashBase64, hash1.saltBase64))
        assertFalse(PinSecurityHelper.verifyPin("1234", hash1.hashBase64, hash1.saltBase64))
        assertFalse(PinSecurityHelper.isValidPinFormat("12"))
        assertFalse(PinSecurityHelper.isValidPinFormat("abcd"))

        val code = InviteCodeGenerator.generateCode()
        assertEquals(8, code.length)
        assertTrue(InviteCodeGenerator.isValidCodeFormat(InviteCodeGenerator.normalizeCode(" $code ")))
    }
}
