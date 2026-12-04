package com.example.model

data class RegulationStrategy(
    val id: String,
    val title: String,
    val childPrompt: String,
    val parentTip: String,
    val iconKey: String,
    val hasBreathingTimer: Boolean = false,
)

object RegulationToolboxCatalog {
    val STRATEGIES: List<RegulationStrategy> = listOf(
        RegulationStrategy(
            id = "slow_breathing",
            title = "Practice slow breathing",
            childPrompt = "Smell the warm cocoa for 4 seconds, hold gently for 4, and blow to cool it down for 4.",
            parentTip = "Model slow breathing alongside your child without demanding immediate compliance.",
            iconKey = "air",
            hasBreathingTimer = true,
        ),
        RegulationStrategy(
            id = "short_break",
            title = "Take a short break",
            childPrompt = "Step away for a few quiet minutes so your brain and body can recharge.",
            parentTip = "Frame breaks as a supportive reset—never as a punishment or time-out.",
            iconKey = "timer",
        ),
        RegulationStrategy(
            id = "drink_water",
            title = "Drink some water",
            childPrompt = "Take five slow sips of cool water and feel your shoulders relax.",
            parentTip = "Hydration provides a simple sensory reset during transitions.",
            iconKey = "water",
        ),
        RegulationStrategy(
            id = "have_snack",
            title = "Have a snack",
            childPrompt = "Check in with your tummy—a crunchy or cozy snack can help fuel your body.",
            parentTip = "Low energy or hunger often shows up as frustration or overwhelm.",
            iconKey = "snack",
        ),
        RegulationStrategy(
            id = "ask_help",
            title = "Ask for help",
            childPrompt = "You can say: 'I need help,' 'I need a minute,' or 'This feels tricky right now.'",
            parentTip = "Celebrate every time your child uses words or gestures to communicate a need.",
            iconKey = "help",
        ),
        RegulationStrategy(
            id = "quiet_space",
            title = "Find a quiet space",
            childPrompt = "Visit your cozy corner with a pillow, book, or favorite stuffed animal.",
            parentTip = "Reduce noise and bright stimulation while staying warmly available nearby.",
            iconKey = "quiet",
        ),
        RegulationStrategy(
            id = "movement_break",
            title = "Take a movement break",
            childPrompt = "Try 10 star jumps, wall push-ups, or stretch up tall like a tree!",
            parentTip = "Heavy work and rhythmic movement help discharge nervous energy safely.",
            iconKey = "movement",
        ),
    )
}
