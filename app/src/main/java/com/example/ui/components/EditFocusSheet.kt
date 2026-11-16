package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DashboardTileId
import com.example.data.model.DashboardTileSize
import com.example.data.model.DashboardViewDensity
import com.example.data.model.TodayDashboardConfig
import com.example.ui.theme.BevelBorder
import com.example.ui.theme.BevelCard
import com.example.ui.theme.BevelCardInner
import com.example.ui.theme.BevelRecoveryEmerald
import com.example.ui.theme.BevelSleepCyan
import com.example.ui.theme.BevelStrainAmber
import com.example.ui.theme.BevelStressRose
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditFocusModalSheet(
    config: TodayDashboardConfig,
    onSetDensity: (DashboardViewDensity) -> Unit,
    onAddTile: (DashboardTileId) -> Unit,
    onRemoveTile: (DashboardTileId) -> Unit,
    onMoveTile: (fromIndex: Int, toIndex: Int) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val availableTiles = config.availableTilesToAdd
    val activeTiles = config.activeTiles

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BevelCard,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("edit_focus_sheet")
        ) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Edit Focus",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Customize Today tiles, order & card density",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onResetDefaults,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_focus_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset Defaults",
                            tint = TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset", color = TextSecondary, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(50),
                        color = BevelRecoveryEmerald.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, BevelRecoveryEmerald.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("edit_focus_done_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = BevelRecoveryEmerald
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Standard View vs Expanded View Segmented Switcher
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = "DASHBOARD VIEW DENSITY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp
                    ),
                    color = TextTertiary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = BevelCardInner,
                    border = BorderStroke(1.dp, BevelBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DashboardViewDensity.entries.forEach { density ->
                            val selected = config.viewDensity == density
                            val tag = if (density == DashboardViewDensity.STANDARD) {
                                "density_toggle_standard"
                            } else {
                                "density_toggle_expanded"
                            }
                            Surface(
                                onClick = { onSetDensity(density) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag(tag),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) BevelSleepCyan.copy(alpha = 0.2f) else Color.Transparent,
                                border = if (selected) BorderStroke(1.dp, BevelSleepCyan.copy(alpha = 0.6f)) else null
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = BevelSleepCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = density.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (selected) BevelSleepCyan else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = config.viewDensity.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Scrollable Active Focus & Add Tiles Library
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .testTag("edit_focus_list"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Text(
                        text = "ACTIVE FOCUS (${activeTiles.size}) • DRAG OR TAP ARROWS TO REORDER",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        ),
                        color = BevelRecoveryEmerald,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                itemsIndexed(activeTiles, key = { _, tile -> "active_${tile.key}" }) { index, tile ->
                    ActiveFocusRow(
                        tile = tile,
                        index = index,
                        totalCount = activeTiles.size,
                        canRemove = activeTiles.size > 1,
                        onMoveUp = { onMoveTile(index, index - 1) },
                        onMoveDown = { onMoveTile(index, index + 1) },
                        onDragStep = { stepDelta ->
                            val targetIdx = (index + stepDelta).coerceIn(0, activeTiles.lastIndex)
                            if (targetIdx != index) {
                                onMoveTile(index, targetIdx)
                            }
                        },
                        onRemove = { onRemoveTile(tile) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "ADD TILES (${availableTiles.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        ),
                        color = BevelSleepCyan,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                if (availableTiles.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = BevelCardInner,
                            border = BorderStroke(1.dp, BevelBorder)
                        ) {
                            Text(
                                text = "All available telemetry tiles are currently active on your Today tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    itemsIndexed(availableTiles, key = { _, tile -> "add_${tile.key}" }) { _, tile ->
                        AddTileLibraryRow(
                            tile = tile,
                            onAdd = { onAddTile(tile) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveFocusRow(
    tile: DashboardTileId,
    index: Int,
    totalCount: Int,
    canRemove: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDragStep: (Int) -> Unit,
    onRemove: () -> Unit
) {
    var dragOffsetPx by remember(tile) { mutableFloatStateOf(0f) }
    val rowThresholdPx = with(LocalDensity.current) { 58.dp.toPx() }
    val sizeBadgeColor = if (tile.size == DashboardTileSize.LARGE) BevelStrainAmber else BevelSleepCyan

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(0, dragOffsetPx.roundToInt()) }
            .testTag("active_focus_row_${tile.key}"),
        shape = RoundedCornerShape(14.dp),
        color = BevelCardInner,
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Drag Handle
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .pointerInput(tile, index, totalCount) {
                        detectVerticalDragGestures(
                            onDragEnd = { dragOffsetPx = 0f },
                            onDragCancel = { dragOffsetPx = 0f },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetPx += dragAmount
                                if (dragOffsetPx > rowThresholdPx && index < totalCount - 1) {
                                    dragOffsetPx = 0f
                                    onDragStep(1)
                                } else if (dragOffsetPx < -rowThresholdPx && index > 0) {
                                    dragOffsetPx = 0f
                                    onDragStep(-1)
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.DragHandle,
                    contentDescription = "Reorder ${tile.title}",
                    tint = TextTertiary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = sizeBadgeColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = tile.size.badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = sizeBadgeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tile.categoryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            // Accessible Up/Down reorder buttons
            IconButton(
                onClick = onMoveUp,
                enabled = index > 0,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("move_up_${tile.key}")
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowUpward,
                    contentDescription = "Move ${tile.title} up",
                    tint = if (index > 0) TextSecondary else TextTertiary.copy(alpha = 0.3f),
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onMoveDown,
                enabled = index < totalCount - 1,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("move_down_${tile.key}")
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowDownward,
                    contentDescription = "Move ${tile.title} down",
                    tint = if (index < totalCount - 1) TextSecondary else TextTertiary.copy(alpha = 0.3f),
                    modifier = Modifier.size(18.dp)
                )
            }

            // Instant '-' Remove button
            IconButton(
                onClick = onRemove,
                enabled = canRemove,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("remove_tile_${tile.key}")
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            if (canRemove) BevelStressRose.copy(alpha = 0.18f)
                            else TextTertiary.copy(alpha = 0.12f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Remove ${tile.title}",
                        tint = if (canRemove) BevelStressRose else TextTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddTileLibraryRow(
    tile: DashboardTileId,
    onAdd: () -> Unit
) {
    val sizeBadgeColor = if (tile.size == DashboardTileSize.LARGE) BevelStrainAmber else BevelSleepCyan

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("add_tile_row_${tile.key}"),
        shape = RoundedCornerShape(14.dp),
        color = BevelCardInner,
        border = BorderStroke(1.dp, BevelBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = tile.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = sizeBadgeColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = tile.size.badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = sizeBadgeColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = tile.libraryDescription,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = onAdd,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("add_tile_${tile.key}")
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(BevelRecoveryEmerald.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add ${tile.title}",
                        tint = BevelRecoveryEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
