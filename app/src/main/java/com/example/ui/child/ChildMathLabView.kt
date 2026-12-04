package com.example.ui.child

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.model.ChildProfileProjection
import com.example.model.MathDifficulty
import com.example.model.MathLabEngine
import com.example.model.MathTopic
import com.example.ui.theme.childThemePaletteFor

/**
 * Phase 3: Self-paced local Math Lab.
 * - 8 topics (Add/Sub, Mul/Div, Patterns, Primes, Fractions, Geometry, Logic, Reasoning)
 * - Manual difficulty selector independent of age/grade + optional gentle level-up suggestion
 * - Hints, explanations, unlimited retries, zero timers, zero rankings, zero penalties
 * - Completely independent of behavior chart status
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChildMathLabView(
    profile: ChildProfileProjection,
    onChangeDifficulty: (MathDifficulty) -> Unit,
    onExerciseSolved: (topic: MathTopic, usedHintOrRetry: Boolean) -> Unit,
) {
    val palette = childThemePaletteFor(profile.parsedTheme(), profile.isQuietVisualMode())
    var selectedTopicName by rememberSaveable { mutableStateOf(MathTopic.PATTERNS.name) }
    val selectedTopic = MathTopic.entries.firstOrNull { it.name == selectedTopicName } ?: MathTopic.PATTERNS
    var difficulty by remember(profile.mathDifficulty) { mutableStateOf(profile.parsedMathDifficulty()) }
    var exerciseSeed by rememberSaveable { mutableIntStateOf(1) }
    val exercise = remember(selectedTopic, difficulty, exerciseSeed) {
        MathLabEngine.generateExercise(
            topic = selectedTopic,
            difficulty = difficulty,
            seed = (selectedTopic.ordinal * 997 + difficulty.level * 131 + exerciseSeed * 37).toLong(),
        )
    }

    var answerInput by rememberSaveable(exercise.id) { mutableStateOf("") }
    var showHint by rememberSaveable(exercise.id) { mutableStateOf(false) }
    var solved by rememberSaveable(exercise.id) { mutableStateOf(false) }
    var hadIncorrectAttempt by rememberSaveable(exercise.id) { mutableStateOf(false) }
    var feedbackMessage by rememberSaveable(exercise.id) { mutableStateOf<String?>(null) }
    var consecutiveAtLevel by rememberSaveable(difficulty.name) { mutableIntStateOf(0) }

    val totalSolved = remember(profile.mathTopicsSolved) { profile.mathTopicsSolved.values.sum() }

    fun submitAnswer(candidate: String) {
        if (solved) return
        if (MathLabEngine.validateAnswer(exercise, candidate)) {
            solved = true
            consecutiveAtLevel += 1
            feedbackMessage = "You've figured out something difficult!"
            onExerciseSolved(exercise.topic, showHint || hadIncorrectAttempt)
        } else {
            hadIncorrectAttempt = true
            feedbackMessage = "Mistakes help us discover new things. Try another angle or peek at a hint!"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Math Lab Header
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = palette.accentSoft),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("math_lab_header"),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Calculate, contentDescription = null, tint = palette.accent)
                            Text(
                                text = "Math Lab",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.onAccentSoft,
                            )
                        }
                        Surface(color = palette.accent, shape = RoundedCornerShape(999.dp)) {
                            Text(
                                text = "$totalSolved solved",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.onBanner,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }
                    Text(
                        text = "Explore patterns, primes, logic & geometry at your own pace—no timers, no pressure, unlimited tries.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onAccentSoft.copy(alpha = 0.88f),
                    )
                }
            }

            // Manual Difficulty Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Challenge Level", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MathDifficulty.entries.forEach { tier ->
                        FilterChip(
                            selected = difficulty == tier,
                            onClick = {
                                difficulty = tier
                                onChangeDifficulty(tier)
                                exerciseSeed += 1
                            },
                            label = { Text(tier.label) },
                            modifier = Modifier.testTag("math_diff_${tier.name.lowercase()}"),
                        )
                    }
                }
            }

            // Gentle optional progression prompt after 3 solved in a row
            if (MathLabEngine.shouldSuggestLevelUp(difficulty, consecutiveAtLevel)) {
                val nextTier = difficulty.nextLevelOrSame()
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "You're cruising! Ready to explore ${nextTier.label}?",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                difficulty = nextTier
                                onChangeDifficulty(nextTier)
                                exerciseSeed += 1
                            },
                        ) {
                            Text("Try ${nextTier.label}")
                        }
                    }
                }
            }

            // 8 Math Topic Selector Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Topic", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MathTopic.entries.forEach { topic ->
                        val solvedCount = profile.mathTopicsSolved[topic.name] ?: 0L
                        FilterChip(
                            selected = selectedTopic == topic,
                            onClick = {
                                selectedTopicName = topic.name
                                exerciseSeed += 1
                            },
                            label = {
                                Text(
                                    if (solvedCount > 0) "${topic.shortLabel} ($solvedCount)" else topic.shortLabel
                                )
                            },
                            modifier = Modifier.testTag("math_topic_${topic.name.lowercase()}"),
                        )
                    }
                }
            }

            // Active Exercise Card
            Card(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.5.dp, palette.cardBorder),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("math_exercise_card"),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${exercise.topic.label} • ${exercise.difficulty.label}",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent,
                            fontWeight = FontWeight.Bold,
                        )
                        OutlinedButton(
                            onClick = { exerciseSeed += 1 },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("math_new_puzzle_button"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New")
                        }
                    }

                    Text(
                        text = exercise.prompt,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("math_exercise_prompt"),
                    )

                    val choices = exercise.choices
                    if (choices != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            choices.forEachIndexed { idx, choice ->
                                FilledTonalButton(
                                    onClick = {
                                        answerInput = choice
                                        submitAnswer(choice)
                                    },
                                    enabled = !solved,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("math_choice_$idx"),
                                ) {
                                    Text(choice, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = answerInput,
                            onValueChange = { if (it.length <= 20) answerInput = it },
                            label = { Text("Your answer") },
                            singleLine = true,
                            enabled = !solved,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (!solved && answerInput.isNotBlank()) {
                                        submitAnswer(answerInput)
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("math_answer_input"),
                        )
                        Button(
                            onClick = { submitAnswer(answerInput) },
                            enabled = !solved && answerInput.isNotBlank(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("math_check_answer_button"),
                        ) {
                            Text("Check My Thinking")
                        }
                    }

                    // Hint toggle
                    if (!solved) {
                        OutlinedButton(
                            onClick = { showHint = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("math_hint_button"),
                        ) {
                            Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (showHint) "Hint Shown Below" else "Show a Hint")
                        }
                    }

                    if (showHint) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("math_hint_box"),
                        ) {
                            Text(
                                text = "Hint: ${exercise.hint}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    if (feedbackMessage != null) {
                        Surface(
                            color = if (solved) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("math_feedback_box"),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(
                                        imageVector = if (solved) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = if (solved) MaterialTheme.colorScheme.secondary else palette.accent,
                                    )
                                    Text(
                                        text = feedbackMessage!!,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                if (solved) {
                                    Text(
                                        text = "Why it works: ${exercise.explanation}",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Button(
                                        onClick = { exerciseSeed += 1 },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("math_next_puzzle_button"),
                                    ) {
                                        Text("Next Discovery")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}
