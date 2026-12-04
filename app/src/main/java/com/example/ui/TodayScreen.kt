package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BehaviorEvent
import com.example.model.CategoryPolarity
import com.example.model.ChartColor
import com.example.model.ChildPersonalizationHelpers
import com.example.model.ChildRequest
import com.example.model.EventType
import com.example.model.Family
import com.example.ui.theme.bandFor
import com.example.ui.theme.clipChartPalette
import java.text.SimpleDateFormat
import java.util.Locale

private data class PendingChartChange(
    val eventType: EventType,
    val targetColor: ChartColor,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    family: Family,
    todayEvents: List<BehaviorEvent>,
    lastUndoableEvent: BehaviorEvent?,
    isMutating: Boolean,
    celebrationToken: Long,
    onEnterChildMode: () -> Unit,
    onOpenToolbox: () -> Unit,
    onRecordChange: (
        eventType: EventType,
        targetColor: ChartColor,
        category: String?,
        polarity: CategoryPolarity,
        notes: String?,
        recoveryEvent: Boolean,
    ) -> Unit,
    onUndo: () -> Unit,
    childRequests: List<ChildRequest> = emptyList(),
    onAcknowledgeChildRequest: (String) -> Unit = {},
    isOfflineOrCached: Boolean = false,
    hasPendingWrites: Boolean = false,
) {
    var pendingChange by remember { mutableStateOf<PendingChartChange?>(null) }
    val currentColor = family.currentChartColor()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header Card with child's status & Child Mode switch
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${ChildPersonalizationHelpers.possessive(family.childName, "Child")} Color Day",
                                style = MaterialTheme.typography.headlineMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val syncSubtitle = when {
                                hasPendingWrites -> "Offline • Changes queued to sync"
                                isOfflineOrCached -> "Showing cached chart • Waiting for connection"
                                else -> "${family.currentDayKey} • Updated by ${family.lastUpdatedByName}"
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isOfflineOrCached || hasPendingWrites) Icons.Rounded.CloudOff else Icons.Rounded.Sync,
                                    contentDescription = null,
                                    tint = if (isOfflineOrCached || hasPendingWrites) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = syncSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("caregiver_sync_status_text"),
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onEnterChildMode,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.testTag("enter_child_mode_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChildCare,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Child View")
                        }
                    }
                }
            }

            // Incoming Child-Initiated Requests (independent of behavior chart color)
            if (childRequests.isNotEmpty()) {
                item {
                    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        ),
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .testTag("caregiver_child_requests_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.MarkChatUnread,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "From ${family.childName} (${childRequests.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            childRequests.take(4).forEach { req ->
                                val reqType = req.parsedRequestType()
                                val sentAt = req.createdAt?.toDate()?.let { timeFmt.format(it) } ?: "Just now"
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Icon(
                                                imageVector = iconForChildRequest(reqType),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp),
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = "${reqType.caregiverLabel}: ${req.detail}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = "${req.deviceNickname} • $sentAt",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        FilledTonalButton(
                                            onClick = { onAcknowledgeChildRequest(req.id) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("ack_child_request_${req.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Mark seen",
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text("Got it")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Large Animated Vertical 5-Color Clip Chart
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp)) {
                    VerticalColorClipChart(
                        family = family,
                        currentColor = currentColor,
                        interactive = !isMutating,
                        onColorSelected = { chosen ->
                            val type = when {
                                chosen == ChartColor.GREEN && currentColor != ChartColor.GREEN -> EventType.SELECT_COLOR
                                chosen.isHigherThan(currentColor) -> EventType.SELECT_COLOR
                                else -> EventType.SELECT_COLOR
                            }
                            pendingChange = PendingChartChange(type, chosen)
                        },
                    )
                }
            }

            // Parent Controls Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Parent Controls",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Button(
                                onClick = {
                                    pendingChange = PendingChartChange(EventType.CLIP_UP, currentColor.clipUp())
                                },
                                enabled = !isMutating && currentColor != ChartColor.PINK,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("clip_up_button"),
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Clip Up", style = MaterialTheme.typography.titleSmall)
                            }
                            FilledTonalButton(
                                onClick = {
                                    pendingChange = PendingChartChange(EventType.CLIP_DOWN, currentColor.clipDown())
                                },
                                enabled = !isMutating && currentColor != ChartColor.RED,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("clip_down_button"),
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Clip Down", style = MaterialTheme.typography.titleSmall)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    pendingChange = PendingChartChange(EventType.RESET_GREEN, ChartColor.GREEN)
                                },
                                enabled = !isMutating && currentColor != ChartColor.GREEN,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("reset_green_button"),
                            ) {
                                Icon(
                                    Icons.Rounded.RestartAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Reset to Green", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onUndo,
                                enabled = !isMutating && lastUndoableEvent != null,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("undo_last_button"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Undo Last", maxLines = 1)
                            }
                        }

                        if (currentColor.isSupportZone()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenToolbox)
                                    .testTag("open_calming_toolbox_banner"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SelfImprovement,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Try a calming strategy together in the Regulation Toolbox →",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Today's Timeline Header
            item {
                Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                    Text(
                        text = "Today's Observations",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "Recorded moments across caregivers (private notes stay hidden in Child View).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (todayEvents.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Fresh start on ${family.labelFor(currentColor)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Tap Clip Up, Clip Down, or any color band above to log an observation.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(todayEvents, key = { it.id.ifBlank { it.clientRequestId } }) { event ->
                    TimelineEventCard(
                        family = family,
                        event = event,
                        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }

        if (family.celebrationsEnabled) {
            GentleSparkleOverlay(triggerToken = celebrationToken)
        }
    }

    // Optional Reason & Notes Bottom Sheet
    val pending = pendingChange
    if (pending != null) {
        LogBehaviorBottomSheet(
            family = family,
            currentColor = currentColor,
            pending = pending,
            onDismiss = { pendingChange = null },
            onConfirm = { category, polarity, notes, recovery ->
                pendingChange = null
                onRecordChange(
                    pending.eventType,
                    pending.targetColor,
                    category,
                    polarity,
                    notes,
                    recovery,
                )
            },
        )
    }
}

@Composable
fun VerticalColorClipChart(
    family: Family,
    currentColor: ChartColor,
    interactive: Boolean,
    largeChildMode: Boolean = false,
    onColorSelected: (ChartColor) -> Unit = {},
) {
    val palette = MaterialTheme.clipChartPalette
    val bandHeight = if (largeChildMode) 96.dp else 76.dp
    val bandSpacing = 10.dp
    val clipOffsetY by animateDpAsState(
        targetValue = (bandHeight + bandSpacing) * currentColor.orderIndex,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "clip_vertical_offset",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vertical_color_clip_chart"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(bandSpacing),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ChartColor.ORDERED_TOP_TO_BOTTOM.forEach { color ->
                val bandColors = palette.bandFor(color)
                val isActive = color == currentColor
                val containerBg by animateColorAsState(
                    targetValue = if (isActive) bandColors.fill else bandColors.softFill,
                    label = "band_bg_${color.name}",
                )
                val contentFg by animateColorAsState(
                    targetValue = if (isActive) bandColors.contentOnFill else bandColors.contentOnSoft,
                    label = "band_fg_${color.name}",
                )

                Surface(
                    color = containerBg,
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = if (isActive) 6.dp else 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(bandHeight)
                        .border(
                            width = if (isActive) 2.5.dp else 1.5.dp,
                            color = if (isActive) bandColors.border else bandColors.border.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(24.dp),
                        )
                        .clip(RoundedCornerShape(24.dp))
                        .then(
                            if (interactive) {
                                Modifier.clickable { onColorSelected(color) }
                            } else {
                                Modifier
                            }
                        )
                        .testTag("chart_band_${color.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 18.dp, end = 126.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = contentFg.copy(alpha = if (isActive) 0.2f else 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(if (largeChildMode) 48.dp else 40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = iconForChartColor(color),
                                    contentDescription = "${color.shortName}: ${family.labelFor(color)}",
                                    tint = contentFg,
                                    modifier = Modifier.size(if (largeChildMode) 28.dp else 22.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                text = family.labelFor(color),
                                style = if (largeChildMode) MaterialTheme.typography.headlineSmall
                                else MaterialTheme.typography.titleLarge,
                                color = contentFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = color.shortName,
                                style = MaterialTheme.typography.labelMedium,
                                color = contentFg.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }
        }

        // Movable animated child clip docked smoothly beside the active color band
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-10).dp, y = clipOffsetY + (bandHeight - 58.dp) / 2)
                .shadow(8.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .border(
                    width = 2.dp,
                    color = palette.bandFor(currentColor).border,
                    shape = RoundedCornerShape(20.dp),
                )
                .padding(horizontal = 10.dp, vertical = 7.dp)
                .testTag("child_movable_clip"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChildAvatarBadge(
                    avatarId = family.childAvatarId,
                    childName = family.childName,
                    size = 42.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = family.childName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 68.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LogBehaviorBottomSheet(
    family: Family,
    currentColor: ChartColor,
    pending: PendingChartChange,
    onDismiss: () -> Unit,
    onConfirm: (category: String?, polarity: CategoryPolarity, notes: String?, recovery: Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val movingUp = pending.targetColor.isHigherThan(currentColor)
    val movingDown = currentColor.isHigherThan(pending.targetColor)
    val isRecoveryCandidate = currentColor.isSupportZone() && movingUp

    var showSupportTab by remember { mutableStateOf(movingDown) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var notes by remember { mutableStateOf("") }
    var markRecovery by remember { mutableStateOf(isRecoveryCandidate) }

    val positiveCategories = family.allPositiveCategories()
    val supportCategories = family.allSupportCategories()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Move clip to ${family.labelFor(pending.targetColor)}",
                style = MaterialTheme.typography.headlineSmall,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ColorPillBadge(color = currentColor, label = family.labelFor(currentColor))
                Text("→", style = MaterialTheme.typography.titleMedium)
                ColorPillBadge(color = pending.targetColor, label = family.labelFor(pending.targetColor))
            }

            Text(
                text = "Optional reason (never auto-penalizes)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !showSupportTab,
                    onClick = { showSupportTab = false },
                    label = { Text("Positive Choices") },
                    modifier = Modifier.testTag("sheet_tab_positive"),
                )
                FilterChip(
                    selected = showSupportTab,
                    onClick = { showSupportTab = true },
                    label = { Text("Support Needed") },
                    modifier = Modifier.testTag("sheet_tab_support"),
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val activeList = if (showSupportTab) supportCategories else positiveCategories
                activeList.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            selectedCategory = if (selectedCategory == cat) null else cat
                            if (cat.equals("Recovering after a difficult moment", ignoreCase = true)) {
                                markRecovery = true
                            }
                        },
                        label = { Text(cat) },
                    )
                }
            }

            if (movingUp || currentColor.isSupportZone()) {
                FilterChip(
                    selected = markRecovery,
                    onClick = { markRecovery = !markRecovery },
                    label = { Text("Recognize recovery after a difficult moment") },
                    modifier = Modifier.testTag("sheet_recovery_toggle"),
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 500) notes = it },
                label = { Text("Private caregiver notes (optional)") },
                supportingText = { Text("Hidden in Child View • ${notes.length}/500") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_notes_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val polarity = when {
                            markRecovery -> CategoryPolarity.RECOVERY
                            selectedCategory != null && !showSupportTab -> CategoryPolarity.POSITIVE
                            selectedCategory != null && showSupportTab -> CategoryPolarity.SUPPORT
                            movingUp -> CategoryPolarity.POSITIVE
                            movingDown -> CategoryPolarity.SUPPORT
                            else -> CategoryPolarity.NEUTRAL
                        }
                        onConfirm(
                            selectedCategory,
                            polarity,
                            notes.takeIf { it.isNotBlank() },
                            markRecovery,
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(2f)
                        .height(50.dp)
                        .testTag("sheet_save_change_button"),
                ) {
                    Text("Save Update", style = MaterialTheme.typography.titleMedium)
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
fun TimelineEventCard(
    family: Family,
    event: BehaviorEvent,
    modifier: Modifier = Modifier,
) {
    val timeFormatter = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val timeText = event.createdAt?.toDate()?.let { timeFormatter.format(it) } ?: "Just now"
    val newColor = event.parsedNewColor()
    val prevColor = event.parsedPreviousColor()

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ColorPillBadge(color = newColor, label = family.labelFor(newColor))
                    if (event.recoveryEvent) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = "Recovery",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (event.undone) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = "Undone",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val headline = when {
                !event.strategyUsed.isNullOrBlank() -> "Used calming tool: ${event.strategyUsed}"
                !event.category.isNullOrBlank() -> event.category
                event.parsedEventType() == EventType.DAILY_RESET -> "Fresh start for a new day"
                prevColor != newColor -> "Moved from ${family.labelFor(prevColor)} to ${family.labelFor(newColor)}"
                else -> "Checked in at ${family.labelFor(newColor)}"
            }

            Text(
                text = headline,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textDecoration = if (event.undone) TextDecoration.LineThrough else TextDecoration.None,
            )

            if (!event.notes.isNullOrBlank()) {
                Text(
                    text = event.notes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Text(
                text = if (event.undone && !event.undoneByName.isNullOrBlank()) {
                    "Logged by ${event.caregiverName} • Undone by ${event.undoneByName}"
                } else {
                    "Logged by ${event.caregiverName}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
