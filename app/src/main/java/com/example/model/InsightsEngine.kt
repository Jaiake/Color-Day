package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TimeOfDayBucket(val label: String, val rangeHint: String) {
    MORNING("Morning", "5 AM – 11 AM"),
    MIDDAY("Midday", "12 PM – 3 PM"),
    AFTERNOON("After School", "4 PM – 6 PM"),
    EVENING("Evening", "7 PM – 4 AM");

    companion object {
        fun fromHour(hour: Int): TimeOfDayBucket = when (hour) {
            in 5..11 -> MORNING
            in 12..15 -> MIDDAY
            in 16..18 -> AFTERNOON
            else -> EVENING
        }
    }
}

data class DayHistorySummary(
    val dayKey: String,
    val recorded: Boolean,
    val endingColor: ChartColor?,
    val highestColor: ChartColor?,
    val positiveCount: Int,
    val supportCount: Int,
    val recoveryCount: Int,
    val observationCount: Int,
)

data class CategoryFrequency(
    val category: String,
    val count: Int,
    val polarity: CategoryPolarity,
)

data class TimeOfDayPattern(
    val bucket: TimeOfDayBucket,
    val positiveCount: Int,
    val supportCount: Int,
    val recoveryCount: Int,
)

data class PeriodInsights(
    val totalDaysInPeriod: Int,
    val recordedDaysCount: Int,
    val unrecordedDaysCount: Int,
    val positiveEventsCount: Int,
    val supportEventsCount: Int,
    val recoveryEventsCount: Int,
    val strategyEventsCount: Int,
    val transitionDifficultyCount: Int,
    val successfulTransitionCount: Int,
    val categoryFrequencies: List<CategoryFrequency>,
    val timeOfDayPatterns: List<TimeOfDayPattern>,
    val daySummaries: List<DayHistorySummary>,
    val positiveTrendDelta: Int, // Positive events in recent half minus prior half
)

/**
 * Computes transparent, observation-based insights without medical diagnoses,
 * predictive scores, or comparisons to other children.
 */
object InsightsEngine {

    /**
     * Filters out undone events and automatic daily reset markers when counting parent observations.
     */
    fun activeObservations(events: List<BehaviorEvent>): List<BehaviorEvent> =
        events.filter { !it.undone && it.parsedEventType() != EventType.DAILY_RESET && it.parsedEventType() != EventType.UNDO }

    fun computePeriodInsights(
        events: List<BehaviorEvent>,
        todayDayKey: String,
        periodDays: Int,
        timeZoneId: String,
    ): PeriodInsights {
        val dayKeys = DailyRoutineClock.recentDayKeys(todayDayKey, periodDays, timeZoneId)
        val dayKeySet = dayKeys.toSet()
        val observations = activeObservations(events).filter { it.dayKey in dayKeySet }
        val byDay = observations.groupBy { it.dayKey }

        val daySummaries = dayKeys.map { key ->
            val dayEvents = byDay[key].orEmpty()
                .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            if (dayEvents.isEmpty()) {
                DayHistorySummary(
                    dayKey = key,
                    recorded = false,
                    endingColor = null,
                    highestColor = null,
                    positiveCount = 0,
                    supportCount = 0,
                    recoveryCount = 0,
                    observationCount = 0,
                )
            } else {
                val endingColor = dayEvents.last().parsedNewColor()
                val highestColor = dayEvents.minByOrNull { it.parsedNewColor().orderIndex }?.parsedNewColor()
                DayHistorySummary(
                    dayKey = key,
                    recorded = true,
                    endingColor = endingColor,
                    highestColor = highestColor,
                    positiveCount = dayEvents.count {
                        it.parsedPolarity() == CategoryPolarity.POSITIVE ||
                            it.parsedPolarity() == CategoryPolarity.RECOVERY
                    },
                    supportCount = dayEvents.count { it.parsedPolarity() == CategoryPolarity.SUPPORT },
                    recoveryCount = dayEvents.count { it.recoveryEvent || it.parsedPolarity() == CategoryPolarity.RECOVERY },
                    observationCount = dayEvents.size,
                )
            }
        }

        val recordedDays = daySummaries.count { it.recorded }
        val unrecordedDays = daySummaries.size - recordedDays

        val positiveEvents = observations.count {
            it.parsedPolarity() == CategoryPolarity.POSITIVE ||
                it.parsedPolarity() == CategoryPolarity.RECOVERY
        }
        val supportEvents = observations.count { it.parsedPolarity() == CategoryPolarity.SUPPORT }
        val recoveryEvents = observations.count { it.recoveryEvent || it.parsedPolarity() == CategoryPolarity.RECOVERY }
        val strategyEvents = observations.count {
            it.parsedEventType() == EventType.REGULATION_STRATEGY || !it.strategyUsed.isNullOrBlank()
        }
        val transitionDifficulties = observations.count {
            it.category?.contains("transition", ignoreCase = true) == true &&
                it.parsedPolarity() == CategoryPolarity.SUPPORT
        }
        val successfulTransitions = observations.count {
            it.category?.contains("transition", ignoreCase = true) == true &&
                it.parsedPolarity() == CategoryPolarity.POSITIVE
        }

        val categoryFrequencies = observations
            .filter { !it.category.isNullOrBlank() }
            .groupBy { it.category!!.trim() to it.parsedPolarity() }
            .map { (key, list) ->
                CategoryFrequency(
                    category = key.first,
                    count = list.size,
                    polarity = key.second,
                )
            }
            .sortedByDescending { it.count }

        val timeOfDayPatterns = TimeOfDayBucket.entries.map { bucket ->
            val bucketEvents = observations.filter { TimeOfDayBucket.fromHour(it.hourOfDay.toInt()) == bucket }
            TimeOfDayPattern(
                bucket = bucket,
                positiveCount = bucketEvents.count {
                    it.parsedPolarity() == CategoryPolarity.POSITIVE ||
                        it.parsedPolarity() == CategoryPolarity.RECOVERY
                },
                supportCount = bucketEvents.count { it.parsedPolarity() == CategoryPolarity.SUPPORT },
                recoveryCount = bucketEvents.count { it.recoveryEvent || it.parsedPolarity() == CategoryPolarity.RECOVERY },
            )
        }

        val midpoint = daySummaries.size / 2
        val olderPositive = daySummaries.take(midpoint).sumOf { it.positiveCount }
        val recentPositive = daySummaries.drop(midpoint).sumOf { it.positiveCount }

        return PeriodInsights(
            totalDaysInPeriod = daySummaries.size,
            recordedDaysCount = recordedDays,
            unrecordedDaysCount = unrecordedDays,
            positiveEventsCount = positiveEvents,
            supportEventsCount = supportEvents,
            recoveryEventsCount = recoveryEvents,
            strategyEventsCount = strategyEvents,
            transitionDifficultyCount = transitionDifficulties,
            successfulTransitionCount = successfulTransitions,
            categoryFrequencies = categoryFrequencies,
            timeOfDayPatterns = timeOfDayPatterns,
            daySummaries = daySummaries,
            positiveTrendDelta = recentPositive - olderPositive,
        )
    }

    fun exportEventsToCsv(family: Family, events: List<BehaviorEvent>): String {
        val sb = StringBuilder()
        sb.appendLine("Day,Timestamp,EventType,PreviousColor,NewColor,Caregiver,Category,Polarity,StrategyUsed,RecoveryEvent,Undone,Notes")
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        events.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.forEach { e ->
            val ts = e.createdAt?.toDate()?.let { isoFormat.format(it) } ?: ""
            sb.appendLine(
                listOf(
                    e.dayKey,
                    ts,
                    e.eventType,
                    family.labelFor(e.parsedPreviousColor()),
                    family.labelFor(e.parsedNewColor()),
                    e.caregiverName,
                    e.category.orEmpty(),
                    e.categoryPolarity,
                    e.strategyUsed.orEmpty(),
                    e.recoveryEvent.toString(),
                    e.undone.toString(),
                    e.notes.orEmpty(),
                ).joinToString(",") { escapeCsv(it) }
            )
        }
        return sb.toString()
    }

    fun exportFamilyJson(family: Family, events: List<BehaviorEvent>): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"childName\": ${escapeJson(family.childName)},\n")
        sb.append("  \"timeZoneId\": ${escapeJson(family.timeZoneId)},\n")
        sb.append("  \"currentColor\": ${escapeJson(family.currentColor)},\n")
        sb.append("  \"eventsCount\": ${events.size},\n")
        sb.append("  \"events\": [\n")
        events.forEachIndexed { idx, e ->
            val comma = if (idx < events.lastIndex) "," else ""
            sb.append(
                "    {\"dayKey\": ${escapeJson(e.dayKey)}, \"eventType\": ${escapeJson(e.eventType)}, " +
                    "\"previousColor\": ${escapeJson(e.previousColor)}, \"newColor\": ${escapeJson(e.newColor)}, " +
                    "\"caregiverName\": ${escapeJson(e.caregiverName)}, \"category\": ${escapeJson(e.category.orEmpty())}, " +
                    "\"polarity\": ${escapeJson(e.categoryPolarity)}, \"strategyUsed\": ${escapeJson(e.strategyUsed.orEmpty())}, " +
                    "\"recoveryEvent\": ${e.recoveryEvent}, \"undone\": ${e.undone}, \"notes\": ${escapeJson(e.notes.orEmpty())}}$comma\n"
            )
        }
        sb.append("  ]\n}")
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    private fun escapeJson(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
        return "\"$escaped\""
    }
}
