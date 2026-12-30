package com.samstechlab.blecontrol

import android.content.SharedPreferences
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AirlineSeatReclineNormal
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.edit

enum class DashboardItemId(val isFullWidth: Boolean) {
    // Quick Tiles (half-width, 2 per row)
    INVERTER(false),
    BATTERY(false),
    CAN_BATTERY(false),
    ENGINE_RPM(false),
    SPEED(false),
    GEAR(false),
    IGNITION(false),
    DOORS(false),
    DRIVER_SEAT(false),
    PASSENGER_SEAT(false),
    LOCKS(false),

    // Control Widgets (full-width)
    LOCK_CONTROL(true),
    INVERTER_CONTROL(true),
    SEAT_HEAT_CONTROL(true),
    VEHICLE_COMMANDS(true),
    VEHICLE_STATUS(true)
}

val DefaultHomeItems: List<DashboardItemId> =
    DashboardItemId.entries.filter { !it.isFullWidth }

val DefaultControlsItems: List<DashboardItemId> =
    DashboardItemId.entries.filter { it.isFullWidth }

const val PREF_HOME_ITEMS_ORDER = "quick_tile_order"
const val PREF_HOME_ITEMS_KNOWN = "quick_tile_known"
const val PREF_CONTROLS_ITEMS_ORDER = "controls_widget_order"
const val PREF_CONTROLS_ITEMS_KNOWN = "controls_widget_known"

fun loadDashboardItems(
    prefs: SharedPreferences,
    orderKey: String,
    knownKey: String,
    defaultItems: List<DashboardItemId>
): List<DashboardItemId> {
    val allIds = DashboardItemId.entries
    val savedRaw = prefs.getString(orderKey, null)
        ?: return defaultItems.toList()

    val saved = savedRaw
        .split(",")
        .filter { it.isNotBlank() }
        .mapNotNull { name -> allIds.find { it.name == name } }
        .distinct()
        .toMutableList()

    // Automatically append any newly introduced default items for this screen
    val knownNames = prefs.getStringSet(knownKey, emptySet()) ?: emptySet()
    val newlyAdded = defaultItems.filter { it.name !in knownNames && it !in saved }
    if (newlyAdded.isNotEmpty()) {
        saved.addAll(newlyAdded)
        saveDashboardItems(prefs, orderKey, knownKey, saved, defaultItems)
    }

    return saved
}

fun saveDashboardItems(
    prefs: SharedPreferences,
    orderKey: String,
    knownKey: String,
    order: List<DashboardItemId>,
    defaultItems: List<DashboardItemId>
) {
    prefs.edit {
        putString(orderKey, order.joinToString(",") { it.name })
        putStringSet(knownKey, defaultItems.map { it.name }.toSet())
    }
}

private data class ItemPlacement(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float
)

private data class LayoutRow(
    val startIndex: Int,
    val endIndex: Int, // inclusive
    val y: Float,
    val height: Float
) {
    val midY: Float get() = y + height / 2f
}

private data class GridLayout(
    val placements: Map<DashboardItemId, ItemPlacement>,
    val rows: List<LayoutRow>,
    val totalHeightPx: Float
)

private fun computeGridLayout(
    items: List<DashboardItemId>,
    measuredHeights: Map<DashboardItemId, Int>,
    fullWidthPx: Float,
    tileWidthPx: Float,
    tileHeightPx: Float,
    defaultCardHeightPx: Float,
    spacingPx: Float
): GridLayout {
    val placements = HashMap<DashboardItemId, ItemPlacement>(items.size)
    val rows = ArrayList<LayoutRow>()
    var cursorY = 0f
    var i = 0
    while (i < items.size) {
        val item = items[i]
        if (item.isFullWidth) {
            val h = measuredHeights[item]?.toFloat() ?: defaultCardHeightPx
            placements[item] = ItemPlacement(0f, cursorY, fullWidthPx, h)
            rows.add(LayoutRow(startIndex = i, endIndex = i, y = cursorY, height = h))
            cursorY += h + spacingPx
            i++
        } else {
            val next = items.getOrNull(i + 1)
            if (next != null && !next.isFullWidth) {
                placements[item] = ItemPlacement(0f, cursorY, tileWidthPx, tileHeightPx)
                placements[next] = ItemPlacement(tileWidthPx + spacingPx, cursorY, tileWidthPx, tileHeightPx)
                rows.add(LayoutRow(startIndex = i, endIndex = i + 1, y = cursorY, height = tileHeightPx))
                cursorY += tileHeightPx + spacingPx
                i += 2
            } else {
                placements[item] = ItemPlacement(0f, cursorY, tileWidthPx, tileHeightPx)
                rows.add(LayoutRow(startIndex = i, endIndex = i, y = cursorY, height = tileHeightPx))
                cursorY += tileHeightPx + spacingPx
                i++
            }
        }
    }
    val totalHeightPx = (cursorY - spacingPx).coerceAtLeast(0f)
    return GridLayout(placements, rows, totalHeightPx)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConfigurableWidgetGrid(
    car: Car,
    activeItems: SnapshotStateList<DashboardItemId>,
    isEditMode: Boolean,
    draggingItemId: DashboardItemId?,
    onDraggingItemChange: (DashboardItemId?) -> Unit,
    onSave: () -> Unit,
    emptyMessage: String,
    emptyEditMessage: String,
    screenName: String,
    preferFullWidthFirstInAddSection: Boolean
) {
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    var dragPosition by remember { mutableStateOf(Offset.Zero) }
    val measuredHeights = remember { mutableStateMapOf<DashboardItemId, Int>() }

    val hiddenItems = DashboardItemId.entries.filter { it !in activeItems }

    if (activeItems.isEmpty()) {
        Text(
            text = if (isEditMode) emptyEditMessage else emptyMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp)
        )
    } else if (!isEditMode) {
        // Lightweight Column + Row layout in normal mode for smooth 120fps scrolling
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            var i = 0
            while (i < activeItems.size) {
                val item = activeItems[i]
                if (item.isFullWidth) {
                    key(item) {
                        DashboardItemContent(
                            itemId = item,
                            car = car,
                            isEditMode = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    i++
                } else {
                    val next = activeItems.getOrNull(i + 1)
                    if (next != null && !next.isFullWidth) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            key(item) {
                                DashboardItemContent(
                                    itemId = item,
                                    car = car,
                                    isEditMode = false,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            key(next) {
                                DashboardItemContent(
                                    itemId = next,
                                    car = car,
                                    isEditMode = false,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        i += 2
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            key(item) {
                                DashboardItemContent(
                                    itemId = item,
                                    car = car,
                                    isEditMode = false,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        i++
                    }
                }
            }
        }
    } else {
        // Edit mode: animated drag-and-drop mixed grid supporting both tiles and full-width cards
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val spacing = 12.dp
            val tileHeight = 112.dp
            val fullWidth = maxWidth
            val tileWidth = (maxWidth - spacing) / 2
            val fullWidthPx = with(density) { fullWidth.toPx() }
            val tileWidthPx = with(density) { tileWidth.toPx() }
            val tileHeightPx = with(density) { tileHeight.toPx() }
            val defaultCardHeightPx = with(density) { 180.dp.toPx() }
            val spacingPx = with(density) { spacing.toPx() }

            val layout = computeGridLayout(
                items = activeItems,
                measuredHeights = measuredHeights,
                fullWidthPx = fullWidthPx,
                tileWidthPx = tileWidthPx,
                tileHeightPx = tileHeightPx,
                defaultCardHeightPx = defaultCardHeightPx,
                spacingPx = spacingPx
            )
            val totalHeightDp = with(density) { layout.totalHeightPx.toDp() }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalHeightDp)
            ) {
                activeItems.forEach { itemId ->
                    key(itemId) {
                        val placement = layout.placements[itemId]
                        if (placement != null) {
                            val isDragging = draggingItemId == itemId
                            val motionScheme = MaterialTheme.motionScheme

                            val animatedX by animateFloatAsState(
                                targetValue = placement.x,
                                animationSpec = motionScheme.defaultSpatialSpec(),
                                label = "itemX"
                            )
                            val animatedY by animateFloatAsState(
                                targetValue = placement.y,
                                animationSpec = motionScheme.defaultSpatialSpec(),
                                label = "itemY"
                            )
                            val dragScale by animateFloatAsState(
                                targetValue = if (isDragging) (if (itemId.isFullWidth) 1.03f else 1.06f) else 1f,
                                animationSpec = motionScheme.defaultSpatialSpec(),
                                label = "dragScale"
                            )

                            val itemWidthDp = if (itemId.isFullWidth) fullWidth else tileWidth

                            Box(
                                modifier = Modifier
                                    .width(itemWidthDp)
                                    .then(
                                        if (itemId.isFullWidth) {
                                            Modifier.onSizeChanged { size ->
                                                if (size.height > 0 && measuredHeights[itemId] != size.height) {
                                                    measuredHeights[itemId] = size.height
                                                }
                                            }
                                        } else {
                                            Modifier.height(tileHeight)
                                        }
                                    )
                                    .zIndex(if (isDragging) 10f else 0f)
                                    .graphicsLayer {
                                        translationX = if (isDragging) dragPosition.x else animatedX
                                        translationY = if (isDragging) dragPosition.y else animatedY
                                        scaleX = dragScale
                                        scaleY = dragScale
                                    }
                            ) {
                                DashboardItemContent(
                                    itemId = itemId,
                                    car = car,
                                    isEditMode = true,
                                    modifier = if (itemId.isFullWidth) Modifier.fillMaxWidth() else Modifier.fillMaxSize()
                                )

                                // Overlay captures long-press drag anywhere on the widget and blocks child button clicks in edit mode
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .pointerInput(itemId, tileWidthPx, fullWidthPx, tileHeightPx, spacingPx) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    val liveLayout = computeGridLayout(
                                                        items = activeItems,
                                                        measuredHeights = measuredHeights,
                                                        fullWidthPx = fullWidthPx,
                                                        tileWidthPx = tileWidthPx,
                                                        tileHeightPx = tileHeightPx,
                                                        defaultCardHeightPx = defaultCardHeightPx,
                                                        spacingPx = spacingPx
                                                    )
                                                    val p = liveLayout.placements[itemId]
                                                    if (p != null) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        onDraggingItemChange(itemId)
                                                        dragPosition = Offset(p.x, p.y)
                                                    }
                                                },
                                                onDragEnd = {
                                                    onDraggingItemChange(null)
                                                    onSave()
                                                },
                                                onDragCancel = {
                                                    onDraggingItemChange(null)
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragPosition += dragAmount

                                                    val currentIndex = activeItems.indexOf(itemId)
                                                    if (currentIndex < 0) return@detectDragGesturesAfterLongPress

                                                    val liveLayout = computeGridLayout(
                                                        items = activeItems,
                                                        measuredHeights = measuredHeights,
                                                        fullWidthPx = fullWidthPx,
                                                        tileWidthPx = tileWidthPx,
                                                        tileHeightPx = tileHeightPx,
                                                        defaultCardHeightPx = defaultCardHeightPx,
                                                        spacingPx = spacingPx
                                                    )
                                                    val curPlacement = liveLayout.placements[itemId]
                                                        ?: return@detectDragGesturesAfterLongPress

                                                    if (itemId.isFullWidth) {
                                                        // Move full-width widgets row-by-row so they glide cleanly past
                                                        // 2-tile rows without splitting them or oscillating
                                                        val curRowIdx = liveLayout.rows.indexOfFirst {
                                                            currentIndex in it.startIndex..it.endIndex
                                                        }
                                                        if (curRowIdx >= 0) {
                                                            val dragTop = dragPosition.y
                                                            val dragBottom = dragPosition.y + curPlacement.height
                                                            val prevRow = liveLayout.rows.getOrNull(curRowIdx - 1)
                                                            val nextRow = liveLayout.rows.getOrNull(curRowIdx + 1)

                                                            val newIndex = when {
                                                                prevRow != null && dragTop < prevRow.midY -> prevRow.startIndex
                                                                nextRow != null && dragBottom > nextRow.midY -> nextRow.endIndex
                                                                else -> currentIndex
                                                            }

                                                            if (newIndex != currentIndex) {
                                                                val moved = activeItems.removeAt(currentIndex)
                                                                activeItems.add(newIndex.coerceIn(0, activeItems.size), moved)
                                                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                            }
                                                        }
                                                    } else {
                                                        val centerX = dragPosition.x + curPlacement.width / 2f
                                                        val centerY = dragPosition.y + curPlacement.height / 2f

                                                        var bestIndex = currentIndex
                                                        var bestDistSq = Float.MAX_VALUE
                                                        for (idx in activeItems.indices) {
                                                            val candidate = activeItems[idx]
                                                            val cp = liveLayout.placements[candidate] ?: continue
                                                            val cCenterX = if (candidate.isFullWidth) centerX else cp.x + cp.width / 2f
                                                            val cCenterY = cp.y + cp.height / 2f
                                                            val dx = centerX - cCenterX
                                                            val dy = centerY - cCenterY
                                                            val distSq = dx * dx + dy * dy
                                                            if (distSq < bestDistSq) {
                                                                bestDistSq = distSq
                                                                bestIndex = idx
                                                            }
                                                        }

                                                        if (bestIndex != currentIndex) {
                                                            val moved = activeItems.removeAt(currentIndex)
                                                            activeItems.add(bestIndex, moved)
                                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                )

                                if (!isDragging) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.errorContainer)
                                            .clickable {
                                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                                activeItems.remove(itemId)
                                                onSave()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Remove,
                                            contentDescription = "Remove widget",
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Hidden / available widgets section in Edit Mode with + buttons
    if (isEditMode) {
        HorizontalDivider(
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f),
            modifier = Modifier.padding(top = 4.dp)
        )

        Text(
            text = "Add Widgets",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (hiddenItems.isEmpty()) {
            Text(
                text = "All widgets are currently on your $screenName screen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val hiddenTiles = hiddenItems.filter { !it.isFullWidth }
            val hiddenCards = hiddenItems.filter { it.isFullWidth }

            val renderTiles: @Composable () -> Unit = {
                if (hiddenTiles.isNotEmpty()) {
                    Text(
                        text = "Quick Tiles",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        hiddenTiles.chunked(2).forEach { rowTiles ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowTiles.forEach { itemId ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(112.dp)
                                            .clickable {
                                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                                if (itemId !in activeItems) {
                                                    activeItems.add(itemId)
                                                    onSave()
                                                }
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .alpha(0.65f)
                                        ) {
                                            DashboardItemContent(
                                                itemId = itemId,
                                                car = car,
                                                isEditMode = true,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }

                                        AddBadge(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp),
                                            onClick = {
                                                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                                if (itemId !in activeItems) {
                                                    activeItems.add(itemId)
                                                    onSave()
                                                }
                                            }
                                        )
                                    }
                                }

                                if (rowTiles.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            val renderCards: @Composable () -> Unit = {
                if (hiddenCards.isNotEmpty()) {
                    Text(
                        text = "Control Widgets",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        hiddenCards.forEach { itemId ->
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .alpha(0.65f)
                                ) {
                                    DashboardItemContent(
                                        itemId = itemId,
                                        car = car,
                                        isEditMode = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                // Tap anywhere on the preview card to add it without triggering internal buttons
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clickable {
                                            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                            if (itemId !in activeItems) {
                                                activeItems.add(itemId)
                                                onSave()
                                            }
                                        }
                                )

                                AddBadge(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(12.dp),
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                        if (itemId !in activeItems) {
                                            activeItems.add(itemId)
                                            onSave()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (preferFullWidthFirstInAddSection) {
                renderCards()
                renderTiles()
            } else {
                renderTiles()
                renderCards()
            }
        }
    }
}

@Composable
private fun AddBadge(
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = "Add widget",
            tint = Color.White,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun DashboardItemContent(
    itemId: DashboardItemId,
    car: Car,
    isEditMode: Boolean,
    modifier: Modifier = Modifier
) {
    when (itemId) {
        // Quick Tiles
        DashboardItemId.INVERTER -> {
            InverterTile(car = car, modifier = modifier, isEditMode = isEditMode)
        }
        DashboardItemId.BATTERY -> {
            QuickSettingTile(
                modifier = modifier,
                title = "Battery",
                subtitle = "%.1f V".format(car.battery.getVoltage()),
                isActive = false,
                isEditMode = isEditMode,
                onClick = { },
                icon = Icons.Default.BatteryFull
            )
        }
        DashboardItemId.CAN_BATTERY -> {
            QuickSettingTile(
                modifier = modifier,
                title = "CAN Battery",
                subtitle = "%.1f V".format(car.battery.getCanVoltage()),
                isActive = false,
                isEditMode = isEditMode,
                onClick = { },
                icon = Icons.Default.Bolt
            )
        }
        DashboardItemId.ENGINE_RPM -> {
            QuickSettingTile(
                modifier = modifier,
                title = "Engine RPM",
                subtitle = "%d RPM".format(car.engine.getRpm()),
                isActive = car.engine.isRunning(),
                isEditMode = isEditMode,
                onClick = { },
                icon = Icons.Default.Speed
            )
        }
        DashboardItemId.SPEED -> {
            QuickSettingTile(
                modifier = modifier,
                title = "Speed",
                subtitle = car.speed.getDisplayText(),
                isActive = car.speed.isMoving(),
                isEditMode = isEditMode,
                onClick = { car.speed.toggleUnit() },
                icon = Icons.Default.Speed
            )
        }
        DashboardItemId.GEAR -> {
            QuickSettingTile(
                modifier = modifier,
                title = "Gear",
                subtitle = car.gear.getLabel(),
                isActive = car.gear.isInDriveOrReverse(),
                isEditMode = isEditMode,
                onClick = { },
                icon = Icons.Default.SwapVert
            )
        }
        DashboardItemId.IGNITION -> {
            QuickSettingTile(
                modifier = modifier,
                title = "Ignition",
                subtitle = car.key.getPosition().label,
                isActive = car.key.isInserted(),
                isEditMode = isEditMode,
                onClick = { },
                icon = Icons.Default.Key
            )
        }
        DashboardItemId.DOORS -> {
            QuickSettingTile(
                modifier = modifier,
                title = "Doors",
                subtitle = car.doors.getStatusText(),
                isActive = car.doors.anyDoorOpen(),
                isEditMode = isEditMode,
                onClick = { },
                icon = Icons.Default.DirectionsCar
            )
        }
        DashboardItemId.DRIVER_SEAT -> {
            val driverHeat = car.seatHeat.getDriver()
            val driverHeatActive = driverHeat != SeatHeatLevel.OFF
            QuickSettingTile(
                modifier = modifier,
                title = "Driver Seat",
                subtitle = driverHeat.label,
                isActive = driverHeatActive,
                isEditMode = isEditMode,
                onClick = { car.seatHeat.cycleDriver() },
                icon = if (driverHeatActive) Icons.Default.Whatshot else Icons.Default.AirlineSeatReclineNormal
            )
        }
        DashboardItemId.PASSENGER_SEAT -> {
            val passengerHeat = car.seatHeat.getPassenger()
            val passengerHeatActive = passengerHeat != SeatHeatLevel.OFF
            QuickSettingTile(
                modifier = modifier,
                title = "Passenger Seat",
                subtitle = passengerHeat.label,
                isActive = passengerHeatActive,
                isEditMode = isEditMode,
                onClick = { car.seatHeat.cyclePassenger() },
                icon = if (passengerHeatActive) Icons.Default.Whatshot else Icons.Default.AirlineSeatReclineNormal
            )
        }
        DashboardItemId.LOCKS -> {
            val unlocked = car.locks.anyUnlocked()
            QuickSettingTile(
                modifier = modifier,
                title = "Locks",
                subtitle = car.locks.getStatusText(),
                isActive = unlocked,
                isEditMode = isEditMode,
                onClick = { car.locks.toggle() },
                icon = if (unlocked) Icons.Default.LockOpen else Icons.Default.Lock
            )
        }

        // Control Widgets (solid background in edit mode so widgets don't bleed through during drag)
        DashboardItemId.LOCK_CONTROL -> {
            ControlWidgetContainer(isEditMode = isEditMode, modifier = modifier) {
                LockControlCard(car = car)
            }
        }
        DashboardItemId.INVERTER_CONTROL -> {
            ControlWidgetContainer(isEditMode = isEditMode, modifier = modifier) {
                InverterSwitchCard(car = car)
            }
        }
        DashboardItemId.SEAT_HEAT_CONTROL -> {
            ControlWidgetContainer(isEditMode = isEditMode, modifier = modifier) {
                SeatHeatControlCard(car = car)
            }
        }
        DashboardItemId.VEHICLE_COMMANDS -> {
            ControlWidgetContainer(isEditMode = isEditMode, modifier = modifier) {
                VehicleCommandsCard(car = car)
            }
        }
        DashboardItemId.VEHICLE_STATUS -> {
            ControlWidgetContainer(isEditMode = isEditMode, modifier = modifier) {
                VehicleStatusCard(car = car)
            }
        }
    }
}

@Composable
private fun ControlWidgetContainer(
    isEditMode: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (isEditMode) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            content()
        }
    } else {
        Box(modifier = modifier) {
            content()
        }
    }
}
