package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * Exact five-color vertical clip chart order from top (0) to bottom (4).
 * Parents may customize labels without altering this order.
 */
enum class ChartColor(
    val orderIndex: Int,
    val defaultLabel: String,
    val childFriendlyMessage: String,
    val shortName: String,
) {
    PINK(
        orderIndex = 0,
        defaultLabel = "Outstanding",
        childFriendlyMessage = "You are shining so bright today! Your kind and thoughtful choices make a big difference.",
        shortName = "Pink",
    ),
    PURPLE(
        orderIndex = 1,
        defaultLabel = "Great choices",
        childFriendlyMessage = "Way to go! You are making great choices and taking care of yourself and others.",
        shortName = "Purple",
    ),
    GREEN(
        orderIndex = 2,
        defaultLabel = "Ready to learn",
        childFriendlyMessage = "Every new moment is a fresh start. You are ready to learn, play, and grow!",
        shortName = "Green",
    ),
    YELLOW(
        orderIndex = 3,
        defaultLabel = "Time to reset",
        childFriendlyMessage = "Let's pause together and take a slow breath. You can always try again—we are on your team.",
        shortName = "Yellow",
    ),
    RED(
        orderIndex = 4,
        defaultLabel = "Support needed",
        childFriendlyMessage = "Big feelings are okay, and you are loved no matter what. Let's use a calming tool together.",
        shortName = "Red",
    );

    fun clipUp(): ChartColor = when (this) {
        PINK -> PINK
        PURPLE -> PINK
        GREEN -> PURPLE
        YELLOW -> GREEN
        RED -> YELLOW
    }

    fun clipDown(): ChartColor = when (this) {
        PINK -> PURPLE
        PURPLE -> GREEN
        GREEN -> YELLOW
        YELLOW -> RED
        RED -> RED
    }

    fun isHigherThan(other: ChartColor): Boolean = this.orderIndex < other.orderIndex

    fun isSupportZone(): Boolean = this == YELLOW || this == RED

    companion object {
        val ORDERED_TOP_TO_BOTTOM: List<ChartColor> = listOf(PINK, PURPLE, GREEN, YELLOW, RED)

        fun fromRaw(raw: String?): ChartColor =
            entries.firstOrNull { it.name == raw } ?: GREEN

        fun defaultLabelsMap(): Map<String, String> =
            entries.associate { it.name to it.defaultLabel }
    }
}

enum class EventType {
    CLIP_UP,
    CLIP_DOWN,
    SELECT_COLOR,
    RESET_GREEN,
    DAILY_RESET,
    UNDO,
    REGULATION_STRATEGY;

    companion object {
        fun fromRaw(raw: String?): EventType =
            entries.firstOrNull { it.name == raw } ?: SELECT_COLOR
    }
}

enum class CategoryPolarity {
    POSITIVE,
    SUPPORT,
    NEUTRAL,
    RECOVERY;

    companion object {
        fun fromRaw(raw: String?): CategoryPolarity =
            entries.firstOrNull { it.name == raw } ?: NEUTRAL
    }
}

enum class ChildAvatar(val id: String, val label: String) {
    STAR("star", "Sunny Star"),
    FOX("fox", "Cozy Fox"),
    OWL("owl", "Kind Owl"),
    SUN("sun", "Bright Sun"),
    HEART("heart", "Warm Heart"),
    LEAF("leaf", "Happy Leaf");

    companion object {
        fun fromId(id: String?): ChildAvatar =
            entries.firstOrNull { it.id == id } ?: STAR
    }
}

object DefaultBehaviorCategories {
    val POSITIVE: List<String> = listOf(
        "Following directions",
        "Helping others",
        "Completing responsibilities",
        "Managing frustration",
        "Communicating needs",
        "Showing kindness",
        "Successful transitions",
        "Recovering after a difficult moment",
        "Independent problem-solving",
    )

    val SUPPORT: List<String> = listOf(
        "Difficulty with transitions",
        "Difficulty following directions",
        "Emotional overwhelm",
        "Physical aggression",
        "Disruptive behavior",
        "Frustration",
        "Difficulty communicating needs",
        "Other",
    )

    const val RECOVERY_CATEGORY = "Recovering after a difficult moment"
    const val TRANSITION_DIFFICULTY_CATEGORY = "Difficulty with transitions"
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String? = null,
    val familyId: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Family(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val childName: String = "Aria",
    val childAvatarId: String = ChildAvatar.STAR.id,
    val currentColor: String = ChartColor.GREEN.name,
    val currentDayKey: String = "",
    val lastEventId: String? = null,
    val lastUpdatedByUid: String = "",
    val lastUpdatedByName: String = "",
    val chartVersion: Long = 1L,
    val colorLabels: Map<String, String> = ChartColor.defaultLabelsMap(),
    val customPositiveCategories: List<String> = emptyList(),
    val customSupportCategories: List<String> = emptyList(),
    val timeZoneId: String = "America/Los_Angeles",
    val autoResetEnabled: Boolean = true,
    val resetHour: Long = 5L,
    val resetMinute: Long = 0L,
    val celebrationsEnabled: Boolean = true,
    val lastAcceptedInviteCode: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun currentChartColor(): ChartColor = ChartColor.fromRaw(currentColor)

    fun labelFor(color: ChartColor): String =
        colorLabels[color.name]?.takeIf { it.isNotBlank() } ?: color.defaultLabel

    fun allPositiveCategories(): List<String> =
        (DefaultBehaviorCategories.POSITIVE + customPositiveCategories).distinct()

    fun allSupportCategories(): List<String> =
        (DefaultBehaviorCategories.SUPPORT + customSupportCategories).distinct()
}

@Keep
@IgnoreExtraProperties
data class BehaviorEvent(
    @DocumentId val id: String = "",
    val familyId: String = "",
    val memberUids: List<String> = emptyList(),
    val dayKey: String = "",
    val eventType: String = EventType.SELECT_COLOR.name,
    val previousColor: String = ChartColor.GREEN.name,
    val newColor: String = ChartColor.GREEN.name,
    val caregiverUid: String = "",
    val caregiverName: String = "",
    val category: String? = null,
    val categoryPolarity: String = CategoryPolarity.NEUTRAL.name,
    val strategyUsed: String? = null,
    val recoveryEvent: Boolean = false,
    val notes: String? = null,
    val undone: Boolean = false,
    val undoneByUid: String? = null,
    val undoneByName: String? = null,
    val clientRequestId: String = "",
    val hourOfDay: Long = 12L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun parsedEventType(): EventType = EventType.fromRaw(eventType)
    fun parsedPreviousColor(): ChartColor = ChartColor.fromRaw(previousColor)
    fun parsedNewColor(): ChartColor = ChartColor.fromRaw(newColor)
    fun parsedPolarity(): CategoryPolarity = CategoryPolarity.fromRaw(categoryPolarity)
}

@Keep
@IgnoreExtraProperties
data class CaregiverInvitation(
    @DocumentId val code: String = "",
    val familyId: String = "",
    val familyChildName: String = "Aria",
    val createdByUid: String = "",
    val createdByName: String = "",
    val status: String = "PENDING",
    val expiresAt: Timestamp? = null,
    val usedByUid: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
