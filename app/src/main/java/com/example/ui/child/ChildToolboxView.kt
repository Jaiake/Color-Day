package com.example.ui.child

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.BodyDetectiveCatalog
import com.example.model.BodyDetectiveOption
import com.example.model.ChildProfileProjection
import com.example.model.ChildRequest
import com.example.model.ChildRequestType
import com.example.model.ChildToolboxInventory
import com.example.model.ChildToolboxItem
import com.example.ui.GuidedBreathingCard
import com.example.ui.iconForStrategyKey
import com.example.ui.theme.childThemePaletteFor

/**
 * Phase 2: Inventory-style Regulation Toolbox + single-question-at-a-time Body Detective.
 * Always accessible at every behavior color; using tools never automatically changes behavior colors.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChildToolboxView(
    profile: ChildProfileProjection,
    isSubmittingRequest: Boolean,
    recentChildRequests: List<ChildRequest>,
    onSendChildRequest: ((ChildRequestType, String) -> Unit)?,
    onBodyDetectiveCompleted: (suggestedToolTitle: String) -> Unit,
    onToggleCalmMode: (Boolean) -> Unit,
) {
    val palette = childThemePaletteFor(profile.parsedTheme(), profile.isQuietVisualMode())
    var selectedTool by remember { mutableStateOf<ChildToolboxItem?>(null) }
    var selectedFeeling by remember { mutableStateOf("Calm") }
    var showBodyDetective by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header card
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = palette.accentSoft),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "My Toolbox",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.onAccentSoft,
                    )
                    Text(
                        text = "Every tool in your kit is always open, no matter what color your clip is on. Pick whatever helps your brain and body right now.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onAccentSoft.copy(alpha = 0.88f),
                    )
                }
            }

            // Body Detective launcher card
            Card(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.5.dp, palette.cardBorder),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("body_detective_card"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        color = palette.accentSoft,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.size(52.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Body Detective",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Not sure what would help? Answer one quick clue at a time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalButton(
                        onClick = { showBodyDetective = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("start_body_detective_button"),
                    ) {
                        Text("Start")
                    }
                }
            }

            // 3x3 Inventory Grid (all 9 required regulation tools)
            Text(
                text = "Inventory Kit (${ChildToolboxInventory.ITEMS.size} Tools)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChildToolboxInventory.ITEMS.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowItems.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.25.dp, palette.cardBorder.copy(alpha = 0.7f)),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(106.dp)
                                    .testTag("toolbox_item_${item.id}")
                                    .clickable { selectedTool = item },
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Surface(
                                        color = palette.badgeBg,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = iconForStrategyKey(item.iconKey),
                                                contentDescription = item.title,
                                                tint = palette.accent,
                                                modifier = Modifier.size(24.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = item.shortLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent messages sent to caregivers
            if (recentChildRequests.isNotEmpty()) {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Shared with Parents",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        recentChildRequests.take(4).forEach { req ->
                            Surface(
                                color = if (req.isAcknowledged) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${req.parsedRequestType().title}: ${req.detail}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    if (req.isAcknowledged) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.Favorite,
                                                contentDescription = "Seen by parent",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text("Seen", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    } else {
                                        Text(
                                            "Sent",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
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

    // Selected inventory tool detail modal sheet
    val tool = selectedTool
    if (tool != null) {
        ModalBottomSheet(onDismissRequest = { selectedTool = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        color = palette.accentSoft,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = iconForStrategyKey(tool.iconKey),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    Column {
                        Text(tool.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Using this tool never changes your behavior color.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Text(tool.guidance, style = MaterialTheme.typography.bodyLarge)

                if (tool.hasBreathingGuide) {
                    GuidedBreathingCard()
                }

                if (tool.id == "share_feeling") {
                    Text("How are you feeling right now?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val feelings = listOf("Calm", "Curious", "Proud", "Frustrated", "Overwhelmed", "Tired", "Worried")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        feelings.forEach { feeling ->
                            FilterChip(
                                selected = selectedFeeling == feeling,
                                onClick = { selectedFeeling = feeling },
                                label = { Text(feeling) },
                            )
                        }
                    }
                }

                if (tool.id == "quiet_space" && !profile.calmModeEnabled) {
                    OutlinedButton(
                        onClick = { onToggleCalmMode(true) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Turn On Calm Mode Right Now")
                    }
                }

                if (onSendChildRequest != null) {
                    Button(
                        onClick = {
                            val detail = if (tool.id == "share_feeling") selectedFeeling else tool.requestDetail
                            onSendChildRequest(tool.linkedRequestType, detail)
                            selectedTool = null
                        },
                        enabled = !isSubmittingRequest,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("toolbox_send_to_parent_button"),
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (tool.linkedRequestType == ChildRequestType.USED_STRATEGY) {
                                "Tell Parents I Used This Tool"
                            } else {
                                "Let Parents Know"
                            }
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // Body Detective single-question-at-a-time modal sheet
    if (showBodyDetective) {
        BodyDetectiveSheet(
            calmMode = profile.isQuietVisualMode(),
            onDismiss = { showBodyDetective = false },
            onTrySuggestedTool = { toolId ->
                showBodyDetective = false
                val found = ChildToolboxInventory.ITEMS.firstOrNull { it.id == toolId }
                onBodyDetectiveCompleted(found?.title ?: "Body check-in")
                selectedTool = found
            },
            onEnableCalmMode = { onToggleCalmMode(true) },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BodyDetectiveSheet(
    calmMode: Boolean,
    onDismiss: () -> Unit,
    onTrySuggestedTool: (String) -> Unit,
    onEnableCalmMode: () -> Unit,
) {
    val steps = BodyDetectiveCatalog.STEPS
    var currentStepIndex by remember { mutableIntStateOf(0) }
    val chosenOptions = remember { mutableStateListOf<BodyDetectiveOption>() }
    val isSummary = currentStepIndex >= steps.size

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Body Detective", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }

            LinearProgressIndicator(
                progress = { ((currentStepIndex).coerceAtMost(steps.size)).toFloat() / steps.size.toFloat() },
                modifier = Modifier.fillMaxWidth().height(8.dp),
            )

            if (!isSummary) {
                val step = steps[currentStepIndex]
                Text(
                    text = "Clue ${currentStepIndex + 1} of ${steps.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = step.question,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("body_detective_question"),
                )
                Text(
                    text = step.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    step.options.forEachIndexed { idx, opt ->
                        FilledTonalButton(
                            onClick = {
                                chosenOptions.add(opt)
                                currentStepIndex += 1
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("body_detective_option_$idx"),
                        ) {
                            Text(opt.label, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            } else {
                // Prioritize the first non-default body/sensory need, or breathing/help
                val recommended = chosenOptions.firstOrNull {
                    it.suggestedToolId in listOf("water", "snack", "bathroom", "quiet_space", "movement", "take_break", "ask_help")
                } ?: chosenOptions.lastOrNull()
                val recommendedTool = ChildToolboxInventory.ITEMS.firstOrNull { it.id == recommended?.suggestedToolId }
                    ?: ChildToolboxInventory.ITEMS.first()

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().testTag("body_detective_result"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("Case Solved!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = recommended?.supportiveSummary
                                ?: "Nice detective work listening to your body and mind!",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = "Helpful tool idea: ${recommendedTool.title}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                if (!calmMode && recommendedTool.id in listOf("quiet_space", "breathing", "take_break")) {
                    OutlinedButton(
                        onClick = onEnableCalmMode,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("Switch On Calm Mode")
                    }
                }

                Button(
                    onClick = { onTrySuggestedTool(recommendedTool.id) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("body_detective_open_tool_button"),
                ) {
                    Text("Open ${recommendedTool.title}")
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}
