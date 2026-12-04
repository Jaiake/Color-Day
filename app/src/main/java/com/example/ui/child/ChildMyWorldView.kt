package com.example.ui.child

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.AvatarAccessory
import com.example.model.AvatarOutfit
import com.example.model.ChildAvatar
import com.example.model.ChildProfileProjection
import com.example.model.ChildThemeId
import com.example.model.ChildWorldScene
import com.example.model.WorldBackgroundId
import com.example.model.WorldCatalog
import com.example.model.WorldItemCategory
import com.example.model.WorldItemDef
import com.example.ui.theme.PersonalizedChildAvatar
import com.example.ui.theme.childThemePaletteFor

/**
 * Phase 3: Lightweight customizable 2D personal environment ("My World") + Avatar & Theme Studio.
 * Children personalize avatar appearance, clothing/accessories, theme, background, blocks,
 * plants/trees, small buildings, and environmental objects and save their creations.
 * Creations are NEVER removed or damaged because of behavior chart changes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChildMyWorldView(
    profile: ChildProfileProjection,
    onSaveWorldAndAvatar: (
        avatarId: String,
        outfitId: String,
        accessoryId: String,
        themeId: ChildThemeId,
        scene: ChildWorldScene,
    ) -> Unit,
) {
    val initialScene = remember(profile.worldScene) { profile.parsedWorldScene() }
    var selectedAvatarId by remember(profile.childAvatarId) { mutableStateOf(profile.childAvatarId) }
    var selectedOutfitId by remember(profile.avatarOutfit) { mutableStateOf(profile.avatarOutfit) }
    var selectedAccessoryId by remember(profile.avatarAccessory) { mutableStateOf(profile.avatarAccessory) }
    var selectedTheme by remember(profile.selectedTheme) { mutableStateOf(profile.parsedTheme()) }
    var selectedBg by remember(initialScene.backgroundId) { mutableStateOf(WorldBackgroundId.fromId(initialScene.backgroundId)) }

    val slots = remember(initialScene.slots) {
        mutableStateMapOf<String, String>().apply { putAll(initialScene.slots) }
    }
    var activeSlot by rememberSaveable { mutableIntStateOf(4) }
    var selectedCategoryName by rememberSaveable { mutableStateOf(WorldItemCategory.BLOCKS.name) }
    val selectedCategory = WorldItemCategory.entries.firstOrNull { it.name == selectedCategoryName }
        ?: WorldItemCategory.BLOCKS
    var activeEditorTab by rememberSaveable { mutableStateOf("WORLD") } // "WORLD", "AVATAR", "THEME"

    val palette = childThemePaletteFor(selectedTheme, profile.isQuietVisualMode())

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
            // Live 2D World Scene Preview Card
            Card(
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.5.dp, palette.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("my_world_scene_canvas"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp),
                ) {
                    WorldSceneBackgroundCanvas(
                        bgId = selectedBg,
                        calmMode = profile.isQuietVisualMode(),
                    )

                    // Child Avatar standing proudly in the world
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PersonalizedChildAvatar(
                                avatarId = selectedAvatarId,
                                outfitId = selectedOutfitId,
                                accessoryId = selectedAccessoryId,
                                childName = profile.childName,
                                size = 50.dp,
                            )
                            Surface(
                                color = Color.Black.copy(alpha = 0.42f),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    text = profile.dashboardTitle(),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    // 2x6 Interactive Modular Decoration Grid along the ground plane
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (row in 0 until 2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                for (col in 0 until 6) {
                                    val idx = row * 6 + col
                                    val item = WorldCatalog.byId(slots["$idx"])
                                    val isSelected = activeSlot == idx
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(64.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isSelected) Color.White.copy(alpha = 0.34f)
                                                else Color.Black.copy(alpha = 0.14f)
                                            )
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                                                shape = RoundedCornerShape(12.dp),
                                            )
                                            .semantics {
                                                contentDescription = if (item != null) {
                                                    "World slot ${idx + 1}: ${item.label}"
                                                } else {
                                                    "World slot ${idx + 1}: Empty"
                                                }
                                            }
                                            .testTag("world_slot_$idx")
                                            .clickable { activeSlot = idx },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (item != null) {
                                            WorldItemMiniGraphic(item = item, modifier = Modifier.size(44.dp))
                                        } else if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = "Empty slot ${idx + 1}",
                                                tint = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Editor mode selector: World Builder | Avatar Studio | Theme
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("WORLD" to "Build World", "AVATAR" to "My Avatar", "THEME" to "Theme").forEach { (tabId, label) ->
                    FilterChip(
                        selected = activeEditorTab == tabId,
                        onClick = { activeEditorTab = tabId },
                        label = { Text(label) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("world_tab_${tabId.lowercase()}"),
                    )
                }
            }

            when (activeEditorTab) {
                "WORLD" -> {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // Background selector
                            Text("Scene Background", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(WorldBackgroundId.entries) { bg ->
                                    FilterChip(
                                        selected = selectedBg == bg,
                                        onClick = { selectedBg = bg },
                                        label = { Text(bg.label) },
                                    )
                                }
                            }

                            // Slot instructions + clear button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Tap any square above, then pick an item for Spot #${activeSlot + 1}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                if (slots.containsKey("$activeSlot")) {
                                    OutlinedButton(
                                        onClick = { slots.remove("$activeSlot") },
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Clear")
                                    }
                                }
                            }

                            // Item category chips
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                WorldItemCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategoryName = cat.name },
                                        label = { Text(cat.label) },
                                    )
                                }
                            }

                            // Items in selected category
                            val catItems = WorldCatalog.ITEMS.filter { it.category == selectedCategory }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                catItems.forEach { item ->
                                    val isPlacedInActive = slots["$activeSlot"] == item.id
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (isPlacedInActive) palette.accentSoft else MaterialTheme.colorScheme.surfaceContainerLowest,
                                        border = BorderStroke(
                                            width = if (isPlacedInActive) 2.dp else 1.dp,
                                            color = if (isPlacedInActive) palette.accent else MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                        modifier = Modifier
                                            .width(120.dp)
                                            .testTag("world_palette_${item.id}")
                                            .clickable { slots["$activeSlot"] = item.id },
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            WorldItemMiniGraphic(item = item, modifier = Modifier.size(40.dp))
                                            Text(
                                                text = item.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                textAlign = TextAlign.Center,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "AVATAR" -> {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Avatar Character", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(ChildAvatar.entries) { av ->
                                    val isSel = selectedAvatarId == av.id
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(
                                                width = if (isSel) 2.5.dp else 1.dp,
                                                color = if (isSel) palette.accent else MaterialTheme.colorScheme.outlineVariant,
                                                shape = RoundedCornerShape(16.dp),
                                            )
                                            .clickable { selectedAvatarId = av.id }
                                            .padding(8.dp),
                                    ) {
                                        PersonalizedChildAvatar(
                                            avatarId = av.id,
                                            outfitId = selectedOutfitId,
                                            accessoryId = AvatarAccessory.NONE.id,
                                            childName = profile.childName,
                                            size = 46.dp,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(av.label, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }

                            Text("Outfit Style", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AvatarOutfit.entries.forEach { outfit ->
                                    FilterChip(
                                        selected = selectedOutfitId == outfit.id,
                                        onClick = { selectedOutfitId = outfit.id },
                                        label = { Text(outfit.label) },
                                    )
                                }
                            }

                            Text("Accessories", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AvatarAccessory.entries.forEach { acc ->
                                    FilterChip(
                                        selected = selectedAccessoryId == acc.id,
                                        onClick = { selectedAccessoryId = acc.id },
                                        label = { Text(acc.label) },
                                    )
                                }
                            }
                        }
                    }
                }

                "THEME" -> {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.accent)
                                Text("Choose Your World Theme", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "Every theme is always available at every behavior color and syncs across your devices.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            ChildThemeId.entries.forEach { theme ->
                                val tp = childThemePaletteFor(theme, false)
                                val isSel = selectedTheme == theme
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSel) tp.accentSoft else MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(
                                        width = if (isSel) 2.dp else 1.dp,
                                        color = if (isSel) tp.accent else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("theme_option_${theme.name.lowercase()}")
                                        .clickable { selectedTheme = theme },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Surface(
                                            color = tp.accent,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.size(40.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(tp.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(theme.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(theme.tagline, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (isSel) {
                                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = tp.accent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Save button
            Button(
                onClick = {
                    onSaveWorldAndAvatar(
                        selectedAvatarId,
                        selectedOutfitId,
                        selectedAccessoryId,
                        selectedTheme,
                        ChildWorldScene(
                            backgroundId = selectedBg.id,
                            slots = slots.toMap(),
                        ),
                    )
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_my_world_button"),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save My World & Style", style = MaterialTheme.typography.titleMedium)
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun WorldSceneBackgroundCanvas(
    bgId: WorldBackgroundId,
    calmMode: Boolean,
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val (skyTop, skyBottom, groundColor) = if (calmMode) {
            Triple(Color(0xFF546E7A), Color(0xFF78909C), Color(0xFF455A64))
        } else {
            when (bgId) {
                WorldBackgroundId.MEADOW_HILLS -> Triple(Color(0xFF29B6F6), Color(0xFFB3E5FC), Color(0xFF4CAF50))
                WorldBackgroundId.CHALK_STUDIO -> Triple(Color(0xFF1B4332), Color(0xFF2D6A4F), Color(0xFF3E2723))
                WorldBackgroundId.STADIUM_PITCH -> Triple(Color(0xFF0288D1), Color(0xFF81D4FA), Color(0xFF2E7D32))
                WorldBackgroundId.WORLD_ATLAS -> Triple(Color(0xFF0097A7), Color(0xFF80DEEA), Color(0xFFC8A96B))
                WorldBackgroundId.STAR_NEBULA -> Triple(Color(0xFF1A237E), Color(0xFF4A148C), Color(0xFF283593))
                WorldBackgroundId.COZY_GARDEN -> Triple(Color(0xFF8E24AA), Color(0xFFF48FB1), Color(0xFF66BB6A))
            }
        }
        drawRect(brush = Brush.verticalGradient(listOf(skyTop, skyBottom)))
        drawRect(
            color = groundColor,
            topLeft = Offset(0f, h * 0.52f),
            size = Size(w, h * 0.48f),
        )
        if (!calmMode) {
            drawCircle(
                color = Color.White.copy(alpha = 0.25f),
                radius = h * 0.14f,
                center = Offset(w * 0.85f, h * 0.20f),
            )
        }
    }
}

/**
 * Original vector-drawn 2D graphic for each modular My World decoration item.
 */
@Composable
fun WorldItemMiniGraphic(
    item: WorldItemDef,
    modifier: Modifier = Modifier,
) {
    val primary = Color(item.accentHex)
    val secondary = Color(item.secondaryHex)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (item.category) {
            WorldItemCategory.BLOCKS -> {
                drawRoundRect(
                    color = secondary,
                    topLeft = Offset(w * 0.12f, h * 0.22f),
                    size = Size(w * 0.76f, h * 0.68f),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(w * 0.12f, h * 0.14f),
                    size = Size(w * 0.76f, h * 0.30f),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                if (item.id == "signal_cube") {
                    drawCircle(color = Color.White, radius = w * 0.12f, center = Offset(w * 0.5f, h * 0.56f))
                }
            }
            WorldItemCategory.NATURE -> {
                // Trunk / stem
                drawRect(
                    color = secondary,
                    topLeft = Offset(w * 0.42f, h * 0.52f),
                    size = Size(w * 0.16f, h * 0.40f),
                )
                if (item.id == "pine_tree") {
                    val tri = Path().apply {
                        moveTo(w * 0.5f, h * 0.08f)
                        lineTo(w * 0.86f, h * 0.60f)
                        lineTo(w * 0.14f, h * 0.60f)
                        close()
                    }
                    drawPath(tri, color = primary)
                } else {
                    drawCircle(color = primary, radius = w * 0.28f, center = Offset(w * 0.5f, h * 0.36f))
                }
            }
            WorldItemCategory.BUILDINGS -> {
                // Base walls
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(w * 0.16f, h * 0.40f),
                    size = Size(w * 0.68f, h * 0.50f),
                    cornerRadius = CornerRadius(4f, 4f),
                )
                // Roof
                val roof = Path().apply {
                    moveTo(w * 0.5f, h * 0.10f)
                    lineTo(w * 0.90f, h * 0.44f)
                    lineTo(w * 0.10f, h * 0.44f)
                    close()
                }
                drawPath(roof, color = secondary)
                // Window / doorway
                drawRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.40f, h * 0.58f),
                    size = Size(w * 0.20f, h * 0.32f),
                )
            }
            WorldItemCategory.OBJECTS -> {
                drawCircle(color = primary, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.48f))
                drawCircle(
                    color = secondary,
                    radius = w * 0.16f,
                    center = Offset(w * 0.5f, h * 0.48f),
                    style = Stroke(width = 4f),
                )
            }
        }
    }
}
