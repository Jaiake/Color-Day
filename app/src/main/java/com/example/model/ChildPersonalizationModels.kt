package com.example.model

import androidx.annotation.Keep
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * Six original, non-copyrighted visual themes children can select independently at any behavior level.
 */
enum class ChildThemeId(
    val displayName: String,
    val tagline: String,
    val worldVerb: String,
) {
    BLOCK_BUILDER(
        displayName = "Block Builder",
        tagline = "Voxel hills, pine groves & creative workshops",
        worldVerb = "Build & Tinker",
    ),
    MATH_LAB(
        displayName = "Math Lab",
        tagline = "Chalkboards, patterns & discovery lab",
        worldVerb = "Discover & Solve",
    ),
    SOCCER_ARENA(
        displayName = "Soccer Arena",
        tagline = "Green pitch, stadium lights & teamwork",
        worldVerb = "Practice & Play",
    ),
    WORLD_EXPLORER(
        displayName = "World Explorer",
        tagline = "Atlas trails, compass roses & world maps",
        worldVerb = "Map & Explore",
    ),
    SPACE_EXPLORER(
        displayName = "Space Explorer",
        tagline = "Starfields, planets & orbital stations",
        worldVerb = "Launch & Wonder",
    ),
    CLASSIC(
        displayName = "Classic",
        tagline = "Warm, colorful & clear My Color Day",
        worldVerb = "Learn & Grow",
    );

    companion object {
        fun fromRaw(raw: String?): ChildThemeId =
            entries.firstOrNull { it.name == raw } ?: CLASSIC
    }
}

enum class AvatarAccessory(val id: String, val label: String) {
    NONE("none", "No Accessory"),
    GLASSES("glasses", "Thinker Glasses"),
    EXPLORER_HAT("explorer_hat", "Explorer Cap"),
    CROWN("crown", "Star Crown"),
    HEADPHONES("headphones", "Cozy Headphones"),
    SOCCER_BAND("soccer_band", "Team Headband"),
    MATH_CAP("math_cap", "Professor Cap"),
    SPACE_VISOR("space_visor", "Star Visor");

    companion object {
        fun fromId(id: String?): AvatarAccessory =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class AvatarOutfit(val id: String, val label: String) {
    CLASSIC("classic", "Everyday Cozy"),
    BUILDER_VEST("builder_vest", "Builder Vest"),
    LAB_COAT("lab_coat", "Discovery Coat"),
    SOCCER_JERSEY("soccer_jersey", "Match Jersey"),
    EXPLORER_JACKET("explorer_jacket", "Field Jacket"),
    SPACE_SUIT("space_suit", "Orbit Suit");

    companion object {
        fun fromId(id: String?): AvatarOutfit =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

enum class MathDifficulty(
    val level: Int,
    val label: String,
    val description: String,
) {
    EXPLORER(
        level = 1,
        label = "Explorer",
        description = "Warm-up numbers, friendly patterns & visual fractions",
    ),
    CHALLENGER(
        level = 2,
        label = "Challenger",
        description = "Multi-step arithmetic, sequences, primes & area puzzles",
    ),
    PROFESSOR(
        level = 3,
        label = "Junior Professor",
        description = "Deep number patterns, prime factors, fractions & deductive logic",
    ),
    MASTER(
        level = 4,
        label = "Discovery Master",
        description = "Rich reasoning challenges, algebra thinking & geometry proofs",
    );

    fun nextLevelOrSame(): MathDifficulty =
        entries.firstOrNull { it.level == this.level + 1 } ?: this

    companion object {
        fun fromRaw(raw: String?): MathDifficulty =
            entries.firstOrNull { it.name == raw } ?: CHALLENGER
    }
}

enum class ChildModuleId(val label: String, val description: String) {
    MY_WORLD("My World", "Customizable 2D personal environment & avatar studio"),
    MATH_LAB("Math Lab", "Self-paced mathematics, patterns & logic puzzles"),
    MY_TOOLBOX("My Toolbox", "Inventory-style regulation tools & Body Detective"),
    MY_DISCOVERIES("My Discoveries", "Permanent personal achievements & milestones"),
    EXPLORER_STUDIO("Explorer Studio", "Interest-based geography, circuit & strategy mini-quests");

    companion object {
        val DEFAULT_ENABLED: List<String> = entries.map { it.name }

        fun fromRaw(raw: String?): ChildModuleId? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class AchievementCategory(val label: String) {
    LEARNING("Learning"),
    CREATIVITY("Creativity"),
    EXPLORATION("Exploration"),
    PERSONAL_DEVELOPMENT("Personal Development"),
}

data class AchievementDefinition(
    val id: String,
    val title: String,
    val description: String,
    val category: AchievementCategory,
    val iconKey: String,
    val autoUnlockHint: String,
    val caregiverAwardable: Boolean = true,
)

object AchievementCatalog {
    val ALL: List<AchievementDefinition> = listOf(
        AchievementDefinition(
            id = "math_explorer",
            title = "Math Explorer",
            description = "Solved your first 3 puzzles in Math Lab.",
            category = AchievementCategory.LEARNING,
            iconKey = "calculate",
            autoUnlockHint = "Solve 3 Math Lab exercises",
        ),
        AchievementDefinition(
            id = "pattern_detective",
            title = "Pattern Detective",
            description = "Cracked number patterns and logic clues.",
            category = AchievementCategory.LEARNING,
            iconKey = "pattern",
            autoUnlockHint = "Solve 2 Number Patterns or Logic puzzles",
        ),
        AchievementDefinition(
            id = "junior_professor",
            title = "Junior Professor",
            description = "Explored 4 or more math topics with curiosity and persistence.",
            category = AchievementCategory.LEARNING,
            iconKey = "school",
            autoUnlockHint = "Solve puzzles across 4+ Math Lab topics",
        ),
        AchievementDefinition(
            id = "brave_learner",
            title = "Brave Learner",
            description = "Kept thinking and tried again on a challenging puzzle.",
            category = AchievementCategory.LEARNING,
            iconKey = "psychology",
            autoUnlockHint = "Solve a puzzle after using a hint or retry, or caregiver award",
        ),
        AchievementDefinition(
            id = "creative_builder",
            title = "Creative Builder",
            description = "Designed and saved your own personalized 2D world.",
            category = AchievementCategory.CREATIVITY,
            iconKey = "construction",
            autoUnlockHint = "Customize and save My World",
        ),
        AchievementDefinition(
            id = "redstone_engineer",
            title = "Redstone Engineer",
            description = "Designed a rich build or solved a circuit logic challenge.",
            category = AchievementCategory.CREATIVITY,
            iconKey = "bolt",
            autoUnlockHint = "Place 5+ items in My World or solve a Logic Circuit quest",
        ),
        AchievementDefinition(
            id = "world_explorer",
            title = "World Explorer",
            description = "Discovered countries, maps, or planets in Explorer Studio.",
            category = AchievementCategory.EXPLORATION,
            iconKey = "public",
            autoUnlockHint = "Complete 2 Explorer Studio discoveries",
        ),
        AchievementDefinition(
            id = "problem_solver",
            title = "Problem Solver",
            description = "Thought carefully through a tricky challenge independently.",
            category = AchievementCategory.EXPLORATION,
            iconKey = "lightbulb",
            autoUnlockHint = "Solve 5 Math or Explorer challenges, or caregiver award",
        ),
        AchievementDefinition(
            id = "body_detective",
            title = "Body Detective",
            description = "Checked in with your body and feelings to notice what helps.",
            category = AchievementCategory.PERSONAL_DEVELOPMENT,
            iconKey = "search",
            autoUnlockHint = "Complete a Body Detective check-in",
        ),
        AchievementDefinition(
            id = "self_advocate",
            title = "Self-Advocate",
            description = "Used your voice or toolbox to share what you needed.",
            category = AchievementCategory.PERSONAL_DEVELOPMENT,
            iconKey = "record_voice_over",
            autoUnlockHint = "Share a need from My Toolbox, or caregiver award",
        ),
        AchievementDefinition(
            id = "comeback_champion",
            title = "Comeback Champion",
            description = "Used a calming tool and bounced back after a tough moment.",
            category = AchievementCategory.PERSONAL_DEVELOPMENT,
            iconKey = "emoji_events",
            autoUnlockHint = "Awarded by a caregiver or after using a calming tool",
        ),
        AchievementDefinition(
            id = "team_player",
            title = "Team Player",
            description = "Showed teamwork, fairness, and kindness with others.",
            category = AchievementCategory.PERSONAL_DEVELOPMENT,
            iconKey = "groups",
            autoUnlockHint = "Awarded by a caregiver for teamwork and kindness",
        ),
    )

    fun byId(id: String): AchievementDefinition? = ALL.firstOrNull { it.id == id }
}

/**
 * Modular 2D My World scene items (original, non-copyrighted geometric & illustrated props).
 */
enum class WorldItemCategory(val label: String) {
    BLOCKS("Blocks"),
    NATURE("Plants & Trees"),
    BUILDINGS("Buildings"),
    OBJECTS("Discovery Props"),
}

data class WorldItemDef(
    val id: String,
    val label: String,
    val category: WorldItemCategory,
    val accentHex: Long,
    val secondaryHex: Long,
)

enum class WorldBackgroundId(val id: String, val label: String) {
    MEADOW_HILLS("meadow_hills", "Voxel Meadow"),
    CHALK_STUDIO("chalk_studio", "Math Chalkboard"),
    STADIUM_PITCH("stadium_pitch", "Soccer Field"),
    WORLD_ATLAS("world_atlas", "Explorer Coast"),
    STAR_NEBULA("star_nebula", "Starry Cosmos"),
    COZY_GARDEN("cozy_garden", "Calm Sky");

    companion object {
        fun fromId(id: String?): WorldBackgroundId =
            entries.firstOrNull { it.id == id } ?: MEADOW_HILLS
    }
}

object WorldCatalog {
    val ITEMS: List<WorldItemDef> = listOf(
        // Blocks
        WorldItemDef("grass_block", "Grass Block", WorldItemCategory.BLOCKS, 0xFF4CAF50, 0xFF795548),
        WorldItemDef("stone_brick", "Stone Brick", WorldItemCategory.BLOCKS, 0xFF78909C, 0xFF546E7A),
        WorldItemDef("signal_cube", "Circuit Cube", WorldItemCategory.BLOCKS, 0xFFE53935, 0xFFFFCDD2),
        WorldItemDef("crystal_block", "Crystal Block", WorldItemCategory.BLOCKS, 0xFF26C6DA, 0xFFB2EBF2),
        // Plants & Trees
        WorldItemDef("pine_tree", "Pine Tree", WorldItemCategory.NATURE, 0xFF2E7D32, 0xFF6D4C41),
        WorldItemDef("blossom_tree", "Blossom Tree", WorldItemCategory.NATURE, 0xFFEC407A, 0xFF6D4C41),
        WorldItemDef("sunflower", "Sunflower", WorldItemCategory.NATURE, 0xFFFFB300, 0xFF388E3C),
        WorldItemDef("cactus", "Desert Cactus", WorldItemCategory.NATURE, 0xFF43A047, 0xFF81C784),
        // Small buildings
        WorldItemDef("cozy_cabin", "Wood Cabin", WorldItemCategory.BUILDINGS, 0xFF8D6E63, 0xFFFFD54F),
        WorldItemDef("math_tower", "Math Observatory", WorldItemCategory.BUILDINGS, 0xFF5C6BC0, 0xFFC5CAE9),
        WorldItemDef("goal_post", "Soccer Goal", WorldItemCategory.BUILDINGS, 0xFFECEFF1, 0xFF2E7D32),
        WorldItemDef("base_camp", "Explorer Tent", WorldItemCategory.BUILDINGS, 0xFFEF6C00, 0xFFFFE0B2),
        // Environmental & discovery objects
        WorldItemDef("compass_pedestal", "World Globe", WorldItemCategory.OBJECTS, 0xFF1E88E5, 0xFF66BB6A),
        WorldItemDef("soccer_ball", "Soccer Ball", WorldItemCategory.OBJECTS, 0xFF263238, 0xFFFFFFFF),
        WorldItemDef("rocket_pad", "Mini Rocket", WorldItemCategory.OBJECTS, 0xFF7E57C2, 0xFFFFCA28),
        WorldItemDef("lantern_lamp", "Glow Lantern", WorldItemCategory.OBJECTS, 0xFFFFCA28, 0xFF5D4037),
    )

    fun byId(id: String?): WorldItemDef? = ITEMS.firstOrNull { it.id == id }
}

/**
 * Inventory-style regulation tools for My Toolbox (all 9 required needs & strategies).
 */
data class ChildToolboxItem(
    val id: String,
    val title: String,
    val shortLabel: String,
    val guidance: String,
    val iconKey: String,
    val linkedRequestType: ChildRequestType,
    val requestDetail: String,
    val hasBreathingGuide: Boolean = false,
)

object ChildToolboxInventory {
    val ITEMS: List<ChildToolboxItem> = listOf(
        ChildToolboxItem(
            id = "water",
            title = "Drink Water",
            shortLabel = "Water",
            guidance = "Take 5 slow sips of cool water. Hydration helps your brain reset and focus.",
            iconKey = "water",
            linkedRequestType = ChildRequestType.REQUEST_WATER_SNACK,
            requestDetail = "Water please",
        ),
        ChildToolboxItem(
            id = "snack",
            title = "Have a Snack",
            shortLabel = "Snack",
            guidance = "Check in with your energy level—fueling your body can make big tasks feel easier.",
            iconKey = "snack",
            linkedRequestType = ChildRequestType.REQUEST_WATER_SNACK,
            requestDetail = "Snack please",
        ),
        ChildToolboxItem(
            id = "bathroom",
            title = "Use the Bathroom",
            shortLabel = "Bathroom",
            guidance = "Pause whatever you're working on and take care of your body right away.",
            iconKey = "bathroom",
            linkedRequestType = ChildRequestType.REQUEST_BREAK,
            requestDetail = "Bathroom break",
        ),
        ChildToolboxItem(
            id = "quiet_space",
            title = "Find a Quiet Space",
            shortLabel = "Quiet Space",
            guidance = "Move somewhere quieter or dimmer for a few minutes to turn down extra noise.",
            iconKey = "quiet",
            linkedRequestType = ChildRequestType.USED_STRATEGY,
            requestDetail = "Find a quiet space",
        ),
        ChildToolboxItem(
            id = "movement",
            title = "Movement Break",
            shortLabel = "Move",
            guidance = "Try 10 star jumps, wall push-ups, or a quick stretch to shake out extra energy.",
            iconKey = "movement",
            linkedRequestType = ChildRequestType.USED_STRATEGY,
            requestDetail = "Take a movement break",
        ),
        ChildToolboxItem(
            id = "breathing",
            title = "Practice Breathing",
            shortLabel = "Breathe",
            guidance = "Follow the 4-4-4 rhythm: breathe in for 4, hold for 4, breathe out slowly for 4.",
            iconKey = "air",
            linkedRequestType = ChildRequestType.USED_STRATEGY,
            requestDetail = "Practice slow breathing",
            hasBreathingGuide = true,
        ),
        ChildToolboxItem(
            id = "ask_help",
            title = "Ask for Help",
            shortLabel = "Ask Help",
            guidance = "Great problem solvers ask for teamwork. Let a parent know what feels tricky.",
            iconKey = "help",
            linkedRequestType = ChildRequestType.ASK_HELP,
            requestDetail = "I need help with something",
        ),
        ChildToolboxItem(
            id = "take_break",
            title = "Take a Break",
            shortLabel = "Break",
            guidance = "Step away for a short 5-minute reset—even great explorers recharge.",
            iconKey = "timer",
            linkedRequestType = ChildRequestType.REQUEST_BREAK,
            requestDetail = "Short 5-minute break",
        ),
        ChildToolboxItem(
            id = "share_feeling",
            title = "Share a Feeling",
            shortLabel = "Feelings",
            guidance = "Naming what you feel helps your brain calm down and helps others understand you.",
            iconKey = "mood",
            linkedRequestType = ChildRequestType.REPORT_FEELING,
            requestDetail = "I want to share how I feel",
        ),
    )
}

/**
 * Single-question-at-a-time Body Detective flow to help children recognize physical & emotional needs.
 */
data class BodyDetectiveOption(
    val label: String,
    val suggestedToolId: String,
    val supportiveSummary: String,
)

data class BodyDetectiveStep(
    val id: String,
    val question: String,
    val subtitle: String,
    val options: List<BodyDetectiveOption>,
)

object BodyDetectiveCatalog {
    val STEPS: List<BodyDetectiveStep> = listOf(
        BodyDetectiveStep(
            id = "energy",
            question = "How does your body's energy feel right now?",
            subtitle = "Notice without judging—you're just gathering clues like a scientist.",
            options = listOf(
                BodyDetectiveOption("Fast or restless", "movement", "A short movement break can help balance fast energy."),
                BodyDetectiveOption("Low or tired", "snack", "Water, a snack, or a cozy break can help recharge low energy."),
                BodyDetectiveOption("Steady & focused", "breathing", "Your energy feels balanced and ready to explore."),
            ),
        ),
        BodyDetectiveStep(
            id = "body_needs",
            question = "Could your body use a quick check-in?",
            subtitle = "Sometimes hungry, thirsty, or bathroom clues feel like frustration.",
            options = listOf(
                BodyDetectiveOption("Thirsty", "water", "A few slow sips of water is a great first step."),
                BodyDetectiveOption("Hungry", "snack", "Fueling up with a snack can help your brain think clearly."),
                BodyDetectiveOption("Need the bathroom", "bathroom", "Taking a bathroom pause right now will help you feel comfortable."),
                BodyDetectiveOption("My body needs feel okay", "breathing", "Great clue! Let's check your environment next."),
            ),
        ),
        BodyDetectiveStep(
            id = "sensory",
            question = "How does the room around you feel?",
            subtitle = "Noise, bright lights, or too many things at once can fill up your brain's space.",
            options = listOf(
                BodyDetectiveOption("Too loud or busy", "quiet_space", "A quiet space or Calm Mode can lower stimulation right away."),
                BodyDetectiveOption("Too many hard tasks", "take_break", "Taking a 5-minute break lets your brain reset."),
                BodyDetectiveOption("Just right", "breathing", "Your space feels comfortable right now."),
            ),
        ),
        BodyDetectiveStep(
            id = "feelings",
            question = "Which feeling clue fits best right now?",
            subtitle = "Every feeling gives helpful information.",
            options = listOf(
                BodyDetectiveOption("Frustrated or stuck", "ask_help", "Asking for help or trying slow breathing can unlock a tricky moment."),
                BodyDetectiveOption("Worried or overwhelmed", "breathing", "Slow 4-4-4 breathing and Calm Mode help steady big waves."),
                BodyDetectiveOption("Calm, curious, or proud", "share_feeling", "Awesome self-awareness! You can share how you feel anytime."),
            ),
        ),
    )
}

/**
 * Intelligence-respecting encouragement library & dynamic child-name formatting utilities.
 */
object ChildPersonalizationHelpers {
    val DEFAULT_ENCOURAGEMENTS: List<String> = listOf(
        "Every day is a new adventure.",
        "Even great explorers need breaks.",
        "Mistakes help us discover new things.",
        "You've figured out something difficult!",
        "What tool might help right now?",
        "One difficult moment doesn't change everything you've accomplished.",
    )

    val SUGGESTED_INTERESTS: List<String> = listOf(
        "Building & Blocks",
        "Mathematics & Puzzles",
        "Gaming & Strategy",
        "Soccer & Sports",
        "World Maps & Flags",
        "Space & Astronomy",
        "Logic & Circuits",
        "Art & Design",
        "Reading & Stories",
        "Nature & Animals",
    )

    val FAVORITE_COLOR_SWATCHES: List<Pair<String, Long>> = listOf(
        "Teal" to 0xFF00897B,
        "Indigo" to 0xFF3949AB,
        "Emerald" to 0xFF2E7D32,
        "Berry" to 0xFFC2185B,
        "Amber" to 0xFFEF6C00,
        "Violet" to 0xFF7B1FA2,
    )

    /**
     * Formats a dynamic possessive name cleanly for any child name (including names ending in "s").
     * Examples: "Emma" -> "Emma's", "Lucas" -> "Lucas'", "" -> "Explorer's".
     */
    fun possessive(childName: String, fallback: String = "Explorer"): String {
        val clean = childName.trim().ifBlank { fallback }
        return if (clean.endsWith("s", ignoreCase = true)) {
            "$clean'"
        } else {
            "$clean's"
        }
    }

    /**
     * Generates personalized dashboard title dynamically from the active child's display name.
     * Examples: "Emma" -> "Emma's World", "Oliver" -> "Oliver's World", "Lucas" -> "Lucas' World".
     */
    fun worldTitleFor(childName: String): String = "${possessive(childName, "Explorer")} World"

    /**
     * Picks an intelligence-respecting supportive message for the current color & profile,
     * incorporating caregiver-customized messages when configured.
     */
    fun supportiveMessageFor(
        color: ChartColor,
        customEncouragements: List<String>,
        daySeed: Int = 0,
    ): String {
        val customPool = customEncouragements.map { it.trim() }.filter { it.isNotBlank() }
        if (customPool.isNotEmpty() && !color.isSupportZone()) {
            return customPool[Math.floorMod(daySeed + color.orderIndex, customPool.size)]
        }
        return when (color) {
            ChartColor.PINK -> "You've figured out something difficult! Your curiosity and thoughtful choices really stand out."
            ChartColor.PURPLE -> "Every day is a new adventure—your focus and problem-solving are shining today."
            ChartColor.GREEN -> "Every day is a new adventure. Ready to explore, create, and discover something new?"
            ChartColor.YELLOW -> "Even great explorers need breaks. What tool might help right now?"
            ChartColor.RED -> "One difficult moment doesn't change everything you've accomplished. Let's pick a helpful tool together."
        }
    }

    /**
     * Computes newly unlocked automatic achievements based on profile progress.
     * Existing earned achievements are ALWAYS preserved (never removed).
     */
    fun computeMergedAchievements(
        existingEarned: Map<String, Long>,
        mathTopicsSolved: Map<String, Long>,
        worldPlacedCount: Int,
        worldSavesCount: Long,
        bodyDetectiveCount: Long,
        explorerSolvedCount: Long,
        usedHintOrRetrySuccess: Boolean = false,
        sentSelfAdvocacyRequest: Boolean = false,
        solvedCircuitQuest: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
    ): Map<String, Long> {
        val merged = existingEarned.toMutableMap()
        fun unlock(id: String) {
            if (!merged.containsKey(id)) merged[id] = nowMs
        }

        val totalMathSolved = mathTopicsSolved.values.sum()
        val distinctMathTopics = mathTopicsSolved.count { it.value > 0L }
        val patternAndLogicCount = (mathTopicsSolved["PATTERNS"] ?: 0L) + (mathTopicsSolved["LOGIC"] ?: 0L)

        if (totalMathSolved >= 3L) unlock("math_explorer")
        if (patternAndLogicCount >= 2L) unlock("pattern_detective")
        if (distinctMathTopics >= 4) unlock("junior_professor")
        if (usedHintOrRetrySuccess) unlock("brave_learner")
        if (worldSavesCount >= 1L) unlock("creative_builder")
        if (worldPlacedCount >= 5 || solvedCircuitQuest) unlock("redstone_engineer")
        if (explorerSolvedCount >= 2L) unlock("world_explorer")
        if (totalMathSolved + explorerSolvedCount >= 5L) unlock("problem_solver")
        if (bodyDetectiveCount >= 1L) unlock("body_detective")
        if (sentSelfAdvocacyRequest) unlock("self_advocate")

        return merged
    }
}

/**
 * Strongly typed wrapper around the worldScene map stored in Firestore for type-safe UI rendering.
 */
@Keep
@IgnoreExtraProperties
data class ChildWorldScene(
    val backgroundId: String = WorldBackgroundId.MEADOW_HILLS.id,
    val slots: Map<String, String> = mapOf(
        "1" to "pine_tree",
        "4" to "cozy_cabin",
        "7" to "compass_pedestal",
        "10" to "sunflower",
    ),
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "backgroundId" to WorldBackgroundId.fromId(backgroundId).id,
        "slots" to slots.filterKeys { it.toIntOrNull() in 0..11 }
            .filterValues { WorldCatalog.byId(it) != null },
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromFirestoreMap(raw: Map<String, Any>?): ChildWorldScene {
            if (raw.isNullOrEmpty()) return ChildWorldScene()
            val bg = WorldBackgroundId.fromId(raw["backgroundId"] as? String).id
            val rawSlots = raw["slots"] as? Map<*, *>
            val parsedSlots = buildMap<String, String> {
                rawSlots?.forEach { (k, v) ->
                    val key = k as? String
                    val value = v as? String
                    if (key != null && key.toIntOrNull() in 0..11 && value != null && WorldCatalog.byId(value) != null) {
                        put(key, value)
                    }
                }
            }
            return ChildWorldScene(backgroundId = bg, slots = parsedSlots)
        }
    }
}
