package com.example

import com.example.data.FamilyRepository
import com.example.model.BehaviorEvent
import com.example.model.CategoryPolarity
import com.example.model.ChartColor
import com.example.model.ChildModuleId
import com.example.model.ChildPersonalizationHelpers
import com.example.model.ChildProfileProjection
import com.example.model.ChildWorldScene
import com.example.model.DEFAULT_CHILD_PROFILE_ID
import com.example.model.DailyRoutineClock
import com.example.model.EventType
import com.example.model.Family
import com.example.model.InsightsEngine
import com.example.model.MathDifficulty
import com.example.model.MathLabEngine
import com.example.model.MathTopic
import com.example.model.SignalGatePuzzle
import com.example.model.TimeOfDayBucket
import com.example.model.WorldBackgroundId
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
            childName = "Maya",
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
        // Multi-child readiness: default childProfileId is preserved on events
        assertEquals(DEFAULT_CHILD_PROFILE_ID, events.first().childProfileId)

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
    fun `parental PIN hashing and cryptographically random invite codes validate accurately`() {
        val hash1 = PinSecurityHelper.hashPin("2468")
        val hash2 = PinSecurityHelper.hashPin("2468")

        assertNotEquals(hash1.saltBase64, hash2.saltBase64)
        assertNotEquals(hash1.hashBase64, hash2.hashBase64)
        assertTrue(PinSecurityHelper.verifyPin("2468", hash1.hashBase64, hash1.saltBase64))
        assertFalse(PinSecurityHelper.verifyPin("1234", hash1.hashBase64, hash1.saltBase64))
        assertFalse(PinSecurityHelper.isValidPinFormat("12"))
        assertFalse(PinSecurityHelper.isValidPinFormat("abcd"))

        val generated = (1..100).map { InviteCodeGenerator.generateCode() }.toSet()
        assertEquals("100 generated 8-char SecureRandom codes should be unique", 100, generated.size)
        generated.forEach { code ->
            assertEquals(8, code.length)
            assertTrue(InviteCodeGenerator.isValidCodeFormat(code))
            assertFalse("Ambiguous chars 0/O/1/I must not be generated", code.any { it in setOf('0', 'O', '1', 'I') })
        }
        val sample = generated.first()
        val withFormatting = " ${sample.substring(0, 4).lowercase()}-${sample.substring(4)} "
        assertEquals(sample, InviteCodeGenerator.normalizeCode(withFormatting))
        assertTrue(InviteCodeGenerator.isValidCodeFormat(InviteCodeGenerator.normalizeCode(withFormatting)))
    }

    @Test
    fun `dynamic child titles and possessive formatting handle arbitrary names, trailing s, accents, and long names`() {
        assertEquals("Emma's World", ChildPersonalizationHelpers.worldTitleFor("Emma"))
        assertEquals("Oliver's World", ChildPersonalizationHelpers.worldTitleFor("Oliver"))
        assertEquals("Lucas' World", ChildPersonalizationHelpers.worldTitleFor("Lucas"))
        assertEquals("Iris' World", ChildPersonalizationHelpers.worldTitleFor("Iris"))
        assertEquals("Mary-Jane's World", ChildPersonalizationHelpers.worldTitleFor("Mary-Jane"))
        assertEquals("O'Connor's World", ChildPersonalizationHelpers.worldTitleFor("O'Connor"))
        assertEquals("Sofía's World", ChildPersonalizationHelpers.worldTitleFor("Sofía"))
        assertEquals("Explorer's World", ChildPersonalizationHelpers.worldTitleFor("   "))

        val longName = "Alexandria-Elizabeth-Montgomery-Sterling"
        assertEquals(40, longName.length)
        assertEquals("$longName's World", ChildPersonalizationHelpers.worldTitleFor(longName))
        assertEquals("Lucas'", ChildPersonalizationHelpers.possessive("Lucas"))
        assertEquals("Maya's", ChildPersonalizationHelpers.possessive("Maya"))
        assertEquals("Child's", ChildPersonalizationHelpers.possessive("", fallback = "Child"))
    }

    @Test
    fun `math lab generates valid exercises across all 8 topics, 4 difficulties, and 15 seeds without spoilers`() {
        for (topic in MathTopic.entries) {
            for (difficulty in MathDifficulty.entries) {
                for (seed in 0 until 15) {
                    val ex = MathLabEngine.generateExercise(topic, difficulty, seed = seed.toLong())
                    assertTrue("Prompt blank for $topic/$difficulty/$seed", ex.prompt.isNotBlank())
                    assertTrue("Hint blank for $topic/$difficulty/$seed", ex.hint.isNotBlank())
                    assertTrue("Explanation blank for $topic/$difficulty/$seed", ex.explanation.isNotBlank())
                    assertTrue(
                        "Correct answer rejected for $topic/$difficulty/$seed (${ex.expectedAnswer})",
                        MathLabEngine.validateAnswer(ex, ex.expectedAnswer),
                    )
                    assertTrue(
                        "Whitespace-padded answer rejected for $topic/$difficulty/$seed",
                        MathLabEngine.validateAnswer(ex, "  ${ex.expectedAnswer.lowercase()}  "),
                    )
                    assertFalse(
                        "Clearly wrong answer accepted for $topic/$difficulty/$seed",
                        MathLabEngine.validateAnswer(ex, "9999999"),
                    )
                    val choices = ex.choices
                    if (!choices.isNullOrEmpty()) {
                        assertTrue(
                            "Expected answer missing from choices for $topic/$difficulty/$seed",
                            choices.any { MathLabEngine.validateAnswer(ex, it) },
                        )
                    }
                    if (topic == MathTopic.PRIMES && difficulty == MathDifficulty.MASTER) {
                        assertFalse(
                            "Master primes prompt must not spoil composite distractors: ${ex.prompt}",
                            ex.prompt.contains("51 = 3") || ex.prompt.contains("91 = 7"),
                        )
                    }
                }
            }
        }

        // Gentle level-up suggestion when child solves 3+ cleanly
        assertTrue(MathLabEngine.shouldSuggestLevelUp(MathDifficulty.EXPLORER, 3))
        assertFalse(MathLabEngine.shouldSuggestLevelUp(MathDifficulty.EXPLORER, 2))
        assertFalse(MathLabEngine.shouldSuggestLevelUp(MathDifficulty.MASTER, 10))
    }

    @Test
    fun `signal gate engine evaluates exact truth tables for all 3 puzzles and starts unsolved`() {
        assertEquals(3, SignalGatePuzzle.entries.size)
        val inputs = listOf(false, true)

        // Puzzle 1: (A AND B) AND (NOT C)
        val p1 = SignalGatePuzzle.GLOW_LAMP_AND_NOT
        assertFalse(p1.evaluate(p1.initialA, p1.initialB, p1.initialC))
        for (a in inputs) for (b in inputs) for (c in inputs) {
            assertEquals(a && b && !c, p1.evaluate(a, b, c))
        }

        // Puzzle 2: (A OR B) AND C
        val p2 = SignalGatePuzzle.BRIDGE_OR_AND
        assertFalse(p2.evaluate(p2.initialA, p2.initialB, p2.initialC))
        for (a in inputs) for (b in inputs) for (c in inputs) {
            assertEquals((a || b) && c, p2.evaluate(a, b, c))
        }

        // Puzzle 3: (A XOR B) AND (NOT C)
        val p3 = SignalGatePuzzle.BEACON_XOR_NOT
        assertFalse(p3.evaluate(p3.initialA, p3.initialB, p3.initialC))
        for (a in inputs) for (b in inputs) for (c in inputs) {
            assertEquals((a xor b) && !c, p3.evaluate(a, b, c))
        }
    }

    @Test
    fun `permanent achievements auto-unlock cleanly and never remove prior achievements`() {
        val existing = mapOf("team_player" to 1000L, "creative_builder" to 2000L)
        val merged = ChildPersonalizationHelpers.computeMergedAchievements(
            existingEarned = existing,
            mathTopicsSolved = mapOf("PATTERNS" to 2L, "PRIMES" to 1L, "FRACTIONS" to 1L, "LOGIC" to 1L),
            worldPlacedCount = 6,
            worldSavesCount = 2L,
            bodyDetectiveCount = 1L,
            explorerSolvedCount = 2L,
            usedHintOrRetrySuccess = true,
            sentSelfAdvocacyRequest = true,
            solvedCircuitQuest = true,
            nowMs = 9999L,
        )

        // Prior achievements MUST remain untouched with original timestamps
        assertEquals(1000L, merged["team_player"])
        assertEquals(2000L, merged["creative_builder"])

        // New automatic achievements unlock
        assertTrue(merged.containsKey("math_explorer"))
        assertTrue(merged.containsKey("pattern_detective"))
        assertTrue(merged.containsKey("junior_professor"))
        assertTrue(merged.containsKey("brave_learner"))
        assertTrue(merged.containsKey("redstone_engineer"))
        assertTrue(merged.containsKey("world_explorer"))
        assertTrue(merged.containsKey("problem_solver"))
        assertTrue(merged.containsKey("body_detective"))
        assertTrue(merged.containsKey("self_advocate"))
    }

    @Test
    fun `child profile projection defaults safely and chart update payload preserves child customized avatar`() {
        val legacyProfile = ChildProfileProjection(
            familyId = "fam_1",
            childName = "Emma",
            enabledModules = listOf("MATH_LAB"), // Even if MY_TOOLBOX omitted, toolbox stays enabled
        )
        assertEquals("Emma's World", legacyProfile.dashboardTitle())
        assertFalse("Sound effects must default to off", legacyProfile.soundEffectsEnabled)
        assertTrue("My Toolbox must always remain enabled", legacyProfile.isModuleEnabled(ChildModuleId.MY_TOOLBOX))
        assertTrue(legacyProfile.isModuleEnabled(ChildModuleId.MATH_LAB))
        assertFalse(legacyProfile.isModuleEnabled(ChildModuleId.MY_WORLD))

        // Neutral default child names (no hardcoded personal name)
        assertEquals("Child", Family().childName)
        assertEquals("Explorer", ChildProfileProjection().childName)

        // Chart updates omit childAvatarId when includeAvatarId=false so child customization is preserved
        val family = Family(id = "fam_1", childName = "Emma", childAvatarId = "star")
        val chartUpdatePayload = FamilyRepository.buildChildProfileProjectionPayload(
            family = family,
            overrideColor = ChartColor.PURPLE,
            overrideDayKey = "2026-12-03",
            overrideChartVersion = 5L,
            includeAvatarId = false,
        )
        assertFalse(
            "Chart update payload must omit childAvatarId to avoid overwriting child's My World avatar",
            chartUpdatePayload.containsKey("childAvatarId"),
        )
        val initialCreatePayload = FamilyRepository.buildChildProfileProjectionPayload(
            family = family,
            overrideColor = ChartColor.GREEN,
            overrideDayKey = "2026-12-03",
            overrideChartVersion = 1L,
            includeAvatarId = true,
        )
        assertEquals("star", initialCreatePayload["childAvatarId"])

        // World scene gracefully handles null/empty or invalid slot IDs
        val parsed = ChildWorldScene.fromFirestoreMap(
            mapOf(
                "backgroundId" to "invalid_bg",
                "slots" to mapOf("1" to "pine_tree", "99" to "pine_tree", "2" to "nonexistent_item"),
            )
        )
        assertEquals(WorldBackgroundId.MEADOW_HILLS.id, parsed.backgroundId)
        assertEquals(mapOf("1" to "pine_tree"), parsed.slots)
    }
}
