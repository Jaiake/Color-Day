package com.example.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.Family
import com.example.model.RegulationStrategy
import com.example.model.RegulationToolboxCatalog
import kotlinx.coroutines.delay

@Composable
fun ToolboxScreen(
    family: Family,
    isMutating: Boolean,
    onLogStrategy: (strategy: RegulationStrategy, clipUpRecovery: Boolean, notes: String?) -> Unit,
) {
    var selectedStrategy by remember { mutableStateOf<RegulationStrategy?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Regulation Toolbox",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Supportive calming tools to practice together. Using a tool or recovering after a tough moment is always worth celebrating—perfection is never required.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            GuidedBreathingCard(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
            )
        }

        items(RegulationToolboxCatalog.STRATEGIES, key = { it.id }) { strategy ->
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .testTag("strategy_card_${strategy.id}"),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = iconForStrategyKey(strategy.iconKey),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strategy.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = strategy.childPrompt,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Caregiver tip: ${strategy.parentTip}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp),
                        )
                    }

                    FilledTonalButton(
                        onClick = { selectedStrategy = strategy },
                        enabled = !isMutating,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("log_strategy_${strategy.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Recognize ${family.childName} Using This Tool")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    val strategyToLog = selectedStrategy
    if (strategyToLog != null) {
        val currentColor = family.currentChartColor()
        var clipUpOnLog by remember(strategyToLog) { mutableStateOf(currentColor.isSupportZone()) }
        var notes by remember(strategyToLog) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { selectedStrategy = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text("Celebrate Calming Strategy") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Record that ${family.childName} practiced \"${strategyToLog.title}\".",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (currentColor != com.example.model.ChartColor.PINK) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Checkbox(
                                checked = clipUpOnLog,
                                onCheckedChange = { clipUpOnLog = it },
                                modifier = Modifier.testTag("strategy_clip_up_checkbox"),
                            )
                            Text(
                                text = "Also clip up to ${family.labelFor(currentColor.clipUp())} to recognize recovery",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { if (it.length <= 500) notes = it },
                        label = { Text("Private caregiver note (optional)") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedStrategy = null
                        onLogStrategy(strategyToLog, clipUpOnLog, notes.takeIf { it.isNotBlank() })
                    },
                    modifier = Modifier.testTag("confirm_log_strategy_button"),
                ) {
                    Text("Save Recognition")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedStrategy = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

/**
 * Interactive 4-4-4 guided slow breathing bubble usable by both children and parents.
 */
@Composable
fun GuidedBreathingCard(modifier: Modifier = Modifier) {
    var running by remember { mutableStateOf(false) }
    var phaseIndex by remember { mutableIntStateOf(0) } // 0 = Breathe In, 1 = Hold Gently, 2 = Blow Out
    var secondsLeft by remember { mutableIntStateOf(4) }

    LaunchedEffect(running) {
        if (!running) {
            phaseIndex = 0
            secondsLeft = 4
            return@LaunchedEffect
        }
        while (running) {
            for (sec in 4 downTo 1) {
                secondsLeft = sec
                delay(1000L)
            }
            phaseIndex = (phaseIndex + 1) % 3
        }
    }

    val targetScale = when {
        !running -> 0.78f
        phaseIndex == 0 -> 1.12f
        phaseIndex == 1 -> 1.12f
        else -> 0.72f
    }
    val bubbleScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
        label = "breathing_bubble_scale",
    )

    val phaseText = when {
        !running -> "Ready to breathe together?"
        phaseIndex == 0 -> "Smell the warm cocoa... ($secondsLeft)"
        phaseIndex == 1 -> "Hold gently... ($secondsLeft)"
        else -> "Cool the cocoa slowly... ($secondsLeft)"
    }

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Guided Cocoa Breathing",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )

            Box(
                modifier = Modifier.size(136.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(114.dp)
                        .scale(bubbleScale)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (running) "$secondsLeft" else "4-4-4",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Text(
                text = phaseText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
            )

            Button(
                onClick = { running = !running },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("breathing_toggle_button"),
            ) {
                Icon(
                    imageVector = if (running) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                )
                Spacer(Modifier.width(6.dp))
                Text(if (running) "Pause Breathing" else "Start Slow Breathing")
            }
        }
    }
}
