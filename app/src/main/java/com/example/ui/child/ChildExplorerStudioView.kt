package com.example.ui.child

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ChildProfileProjection
import com.example.model.SignalGatePuzzle
import com.example.ui.theme.childThemePaletteFor

private enum class ExplorerQuestTrack(val label: String) {
    WORLD_MAPS("World Maps & Flags"),
    LOGIC_CIRCUITS("Signal Circuits"),
    SOCCER_PLAYBOOK("Soccer Strategy"),
    SPACE_SCIENCE("Space Discovery"),
}

private data class ExplorerTriviaQuest(
    val id: String,
    val track: ExplorerQuestTrack,
    val prompt: String,
    val choices: List<String>,
    val answer: String,
    val discoveryFact: String,
    val flagStyle: String? = null,
)

private val EXPLORER_QUESTS: List<ExplorerTriviaQuest> = listOf(
    ExplorerTriviaQuest(
        id = "flag_japan",
        track = ExplorerQuestTrack.WORLD_MAPS,
        prompt = "Which country's flag features a bright crimson circle centered on a crisp white field?",
        choices = listOf("Japan", "Brazil", "Norway", "Kenya"),
        answer = "Japan",
        discoveryFact = "Japan is an island nation in East Asia nicknamed the 'Land of the Rising Sun'!",
        flagStyle = "JAPAN",
    ),
    ExplorerTriviaQuest(
        id = "flag_france",
        track = ExplorerQuestTrack.WORLD_MAPS,
        prompt = "Which country flies three vertical stripes of blue, white, and red?",
        choices = listOf("France", "Germany", "Egypt", "Canada"),
        answer = "France",
        discoveryFact = "France is in Western Europe and is home to the Eiffel Tower and the Alps.",
        flagStyle = "FRANCE",
    ),
    ExplorerTriviaQuest(
        id = "geo_continent",
        track = ExplorerQuestTrack.WORLD_MAPS,
        prompt = "Which continent has the largest number of countries in the world (54 countries)?",
        choices = listOf("Africa", "Europe", "South America", "Australia"),
        answer = "Africa",
        discoveryFact = "Africa spans both hemispheres and includes the Sahara Desert and the Nile River!",
    ),
    ExplorerTriviaQuest(
        id = "soccer_triangle",
        track = ExplorerQuestTrack.SOCCER_PLAYBOOK,
        prompt = "In soccer, why do coaches teach players to form 'passing triangles' on the field?",
        choices = listOf(
            "Gives the ball carrier two open passing angles",
            "Makes the field smaller",
            "Stops the clock",
            "Replaces the goalkeeper",
        ),
        answer = "Gives the ball carrier two open passing angles",
        discoveryFact = "Geometry on the pitch! Triangles create two safe passing lines so defenders can't block both at once.",
    ),
    ExplorerTriviaQuest(
        id = "soccer_pitch",
        track = ExplorerQuestTrack.SOCCER_PLAYBOOK,
        prompt = "If a soccer team plays two 30-minute halves with a 10-minute halftime break, how many minutes from kickoff to final whistle?",
        choices = listOf("70 minutes", "60 minutes", "50 minutes", "80 minutes"),
        answer = "70 minutes",
        discoveryFact = "30 + 10 + 30 = 70 minutes total—nice real-world math on the pitch!",
    ),
    ExplorerTriviaQuest(
        id = "space_orbit",
        track = ExplorerQuestTrack.SPACE_SCIENCE,
        prompt = "Which planet in our solar system is famous for its wide, icy ring system?",
        choices = listOf("Saturn", "Mars", "Mercury", "Venus"),
        answer = "Saturn",
        discoveryFact = "Saturn's rings are made of billions of chunks of water ice and rock orbiting the planet!",
    ),
    ExplorerTriviaQuest(
        id = "space_moon",
        track = ExplorerQuestTrack.SPACE_SCIENCE,
        prompt = "Why do we see different Moon phases (like crescent and full moon) each month?",
        choices = listOf(
            "Sunlight lights different angles of the Moon as it orbits Earth",
            "The Moon changes its physical shape",
            "Clouds cover half the Moon",
            "The Sun turns off at night",
        ),
        answer = "Sunlight lights different angles of the Moon as it orbits Earth",
        discoveryFact = "The Moon takes about 29.5 days to complete one full cycle of phases!",
    ),
)

/**
 * Phase 3: Additional interest-based discovery activities (Geography & Flags, Redstone-inspired
 * Signal Logic Circuits, Soccer Strategy, and Space Science). 100% local, zero timers, zero AI.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChildExplorerStudioView(
    profile: ChildProfileProjection,
    onDiscoverySolved: (isCircuit: Boolean) -> Unit,
) {
    val palette = childThemePaletteFor(profile.parsedTheme(), profile.isQuietVisualMode())
    var selectedTrackName by rememberSaveable { mutableStateOf(ExplorerQuestTrack.WORLD_MAPS.name) }
    val selectedTrack = ExplorerQuestTrack.entries.firstOrNull { it.name == selectedTrackName }
        ?: ExplorerQuestTrack.WORLD_MAPS
    var questIndex by rememberSaveable(selectedTrackName) { mutableIntStateOf(0) }
    var feedback by remember(selectedTrackName, questIndex) { mutableStateOf<String?>(null) }
    var solvedCurrent by remember(selectedTrackName, questIndex) { mutableStateOf(false) }

    // Interactive Logic Circuit state powered by verified SignalGatePuzzle engine
    var puzzleIndex by rememberSaveable { mutableIntStateOf(0) }
    val currentPuzzle = SignalGatePuzzle.entries[puzzleIndex % SignalGatePuzzle.entries.size]
    var switchA by rememberSaveable(puzzleIndex) { mutableStateOf(currentPuzzle.initialA) }
    var switchB by rememberSaveable(puzzleIndex) { mutableStateOf(currentPuzzle.initialB) }
    var switchC by rememberSaveable(puzzleIndex) { mutableStateOf(currentPuzzle.initialC) }
    var circuitSolved by rememberSaveable(puzzleIndex) { mutableStateOf(false) }
    val circuitPowered = currentPuzzle.evaluate(switchA, switchB, switchC)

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
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = palette.accentSoft),
                modifier = Modifier.fillMaxWidth().testTag("explorer_studio_header"),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Explore, contentDescription = null, tint = palette.accent)
                        Text(
                            text = "Explorer Studio",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.onAccentSoft,
                        )
                    }
                    Text(
                        text = "Discover flags, world maps, logic circuits, sports geometry, and space science!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onAccentSoft.copy(alpha = 0.88f),
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ExplorerQuestTrack.entries.forEach { track ->
                    FilterChip(
                        selected = selectedTrack == track,
                        onClick = { selectedTrackName = track.name },
                        label = { Text(track.label) },
                        modifier = Modifier.testTag("explorer_track_${track.name.lowercase()}"),
                    )
                }
            }

            if (selectedTrack == ExplorerQuestTrack.LOGIC_CIRCUITS) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.5.dp, palette.cardBorder),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    modifier = Modifier.fillMaxWidth().testTag("logic_circuit_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = palette.accent)
                            Text(
                                text = currentPuzzle.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = currentPuzzle.description,
                            style = MaterialTheme.typography.bodyMedium,
                        )

                        CircuitToggleRow(currentPuzzle.inputALabel, switchA, "circuit_switch_a") { switchA = it }
                        CircuitToggleRow(currentPuzzle.inputBLabel, switchB, "circuit_switch_b") { switchB = it }
                        CircuitToggleRow(currentPuzzle.inputCLabel, switchC, "circuit_switch_c") { switchC = it }

                        val lampBg = if (circuitPowered) Color(0xFFFFF59D) else MaterialTheme.colorScheme.surfaceContainerHigh
                        val lampFg = if (circuitPowered) Color(0xFF1B3B1E) else MaterialTheme.colorScheme.onSurface
                        Surface(
                            color = lampBg,
                            contentColor = lampFg,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().testTag("circuit_lamp_status"),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (circuitPowered) Icons.Rounded.CheckCircle else Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = if (circuitPowered) Color(0xFF1B5E20) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (circuitPowered) {
                                        "Circuit Powered! ${currentPuzzle.formulaLabel} = TRUE"
                                    } else {
                                        "Lamp is OFF — keep experimenting with the switches!"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = lampFg,
                                )
                            }
                        }

                        if (circuitPowered && !circuitSolved) {
                            Button(
                                onClick = {
                                    circuitSolved = true
                                    onDiscoverySolved(true)
                                },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("claim_circuit_discovery_button"),
                            ) {
                                Text("Log Circuit Discovery")
                            }
                        } else if (circuitSolved) {
                            FilledTonalButton(
                                onClick = { puzzleIndex += 1 },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("next_circuit_puzzle_button"),
                            ) {
                                Text("Try Next Signal Gate")
                            }
                        }
                    }
                }
            } else {
                val trackQuests = remember(selectedTrack) { EXPLORER_QUESTS.filter { it.track == selectedTrack } }
                val quest = trackQuests[questIndex % trackQuests.size]

                Card(
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.5.dp, palette.cardBorder),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val icon = when (selectedTrack) {
                            ExplorerQuestTrack.WORLD_MAPS -> Icons.Rounded.Public
                            ExplorerQuestTrack.SOCCER_PLAYBOOK -> Icons.Rounded.SportsSoccer
                            ExplorerQuestTrack.SPACE_SCIENCE -> Icons.Rounded.RocketLaunch
                            ExplorerQuestTrack.LOGIC_CIRCUITS -> Icons.Rounded.Bolt
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(icon, contentDescription = null, tint = palette.accent)
                            Text(selectedTrack.label, style = MaterialTheme.typography.labelLarge, color = palette.accent, fontWeight = FontWeight.Bold)
                        }

                        if (quest.flagStyle != null) {
                            FlagPreviewCanvas(flagStyle = quest.flagStyle)
                        }

                        Text(quest.prompt, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            quest.choices.forEach { choice ->
                                FilledTonalButton(
                                    onClick = {
                                        if (solvedCurrent) return@FilledTonalButton
                                        if (choice == quest.answer) {
                                            solvedCurrent = true
                                            feedback = quest.discoveryFact
                                            onDiscoverySolved(false)
                                        } else {
                                            feedback = "Interesting guess! Try another clue—mistakes help us discover new things."
                                        }
                                    },
                                    enabled = !solvedCurrent,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(50.dp),
                                ) {
                                    Text(choice)
                                }
                            }
                        }

                        if (feedback != null) {
                            Surface(
                                color = if (solvedCurrent) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = if (solvedCurrent) "Discovery Unlocked!" else "Keep Exploring",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(feedback!!, style = MaterialTheme.typography.bodyMedium)
                                    if (solvedCurrent) {
                                        Button(
                                            onClick = { questIndex += 1 },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text("Next Exploration")
                                        }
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

@Composable
private fun CircuitToggleRow(
    label: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun FlagPreviewCanvas(flagStyle: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().height(96.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (flagStyle) {
                "JAPAN" -> {
                    drawRect(Color.White)
                    drawCircle(
                        color = Color(0xFFBC002D),
                        radius = size.minDimension * 0.30f,
                        center = Offset(size.width / 2f, size.height / 2f),
                    )
                }
                "FRANCE" -> {
                    val third = size.width / 3f
                    drawRect(Color(0xFF0055A4), Offset.Zero, Size(third, size.height))
                    drawRect(Color.White, Offset(third, 0f), Size(third, size.height))
                    drawRect(Color(0xFFEF4135), Offset(third * 2f, 0f), Size(third, size.height))
                }
            }
        }
    }
}
