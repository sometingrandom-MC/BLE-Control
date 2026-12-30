package com.samstechlab.blecontrol

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private val WindowGlassTint = Color(0xFF4FC3F7)
private val WindowGlassHighlight = Color(0xFFE1F5FE)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WindowsScreen(car: Car) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Always send stop if the user leaves the Windows screen or backgrounds the app
    DisposableEffect(car, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                car.windows.stopMove()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            car.windows.stopMove()
        }
    }

    val statusText = car.windows.getLastStatus()
    val isMovingAny = car.windows.getActiveWindow() != null

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        "Windows",
                        fontWeight = FontWeight.Bold,
                    )
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                )
            )
        },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState(), enabled = !isMovingAny)
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 160.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StaggeredEntrance(index = 0) {
                AllWindowsCard(
                    car = car,
                    onStartMove = { dir -> car.windows.startMove(WindowId.ALL, dir) },
                    onStopMove = { car.windows.stopMove(WindowId.ALL) }
                )
            }

            StaggeredEntrance(index = 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WindowControlCard(
                        windowId = WindowId.DRIVER,
                        position = car.windows.getPosition(WindowId.DRIVER),
                        positionText = car.windows.getPositionText(WindowId.DRIVER),
                        moveDirection = activeDirectionFor(car, WindowId.DRIVER),
                        isFront = true,
                        mirrored = false,
                        onStartMove = { dir -> car.windows.startMove(WindowId.DRIVER, dir) },
                        onStopMove = { car.windows.stopMove(WindowId.DRIVER) },
                        modifier = Modifier.weight(1f)
                    )
                    WindowControlCard(
                        windowId = WindowId.PASSENGER,
                        position = car.windows.getPosition(WindowId.PASSENGER),
                        positionText = car.windows.getPositionText(WindowId.PASSENGER),
                        moveDirection = activeDirectionFor(car, WindowId.PASSENGER),
                        isFront = true,
                        mirrored = true,
                        onStartMove = { dir -> car.windows.startMove(WindowId.PASSENGER, dir) },
                        onStopMove = { car.windows.stopMove(WindowId.PASSENGER) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            StaggeredEntrance(index = 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WindowControlCard(
                        windowId = WindowId.REAR_A,
                        position = car.windows.getPosition(WindowId.REAR_A),
                        positionText = car.windows.getPositionText(WindowId.REAR_A),
                        moveDirection = activeDirectionFor(car, WindowId.REAR_A),
                        isFront = false,
                        mirrored = false,
                        onStartMove = { dir -> car.windows.startMove(WindowId.REAR_A, dir) },
                        onStopMove = { car.windows.stopMove(WindowId.REAR_A) },
                        modifier = Modifier.weight(1f)
                    )
                    WindowControlCard(
                        windowId = WindowId.REAR_B,
                        position = car.windows.getPosition(WindowId.REAR_B),
                        positionText = car.windows.getPositionText(WindowId.REAR_B),
                        moveDirection = activeDirectionFor(car, WindowId.REAR_B),
                        isFront = false,
                        mirrored = true,
                        onStartMove = { dir -> car.windows.startMove(WindowId.REAR_B, dir) },
                        onStopMove = { car.windows.stopMove(WindowId.REAR_B) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (statusText != null) {
                val isError = statusText.startsWith("ERR", ignoreCase = true) ||
                    statusText.equals("Not connected", ignoreCase = true)
                val isActiveStatus = statusText.startsWith("MOVING", ignoreCase = true) ||
                    statusText.startsWith("WAKING", ignoreCase = true)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .glassEffect(cornerRadius = 18.dp, alpha = 0.08f),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (isActiveStatus || isError) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            isError -> MaterialTheme.colorScheme.error
                            isActiveStatus -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

private fun activeDirectionFor(car: Car, windowId: WindowId): WindowMoveDirection = when {
    car.windows.isMoving(windowId, WindowMoveDirection.DOWN) -> WindowMoveDirection.DOWN
    car.windows.isMoving(windowId, WindowMoveDirection.UP) -> WindowMoveDirection.UP
    car.windows.isMoving(windowId, WindowMoveDirection.RESTORE) -> WindowMoveDirection.RESTORE
    else -> WindowMoveDirection.STOP
}

@Composable
private fun AllWindowsCard(
    car: Car,
    onStartMove: (WindowMoveDirection) -> Unit,
    onStopMove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDownHeld = car.windows.isDirectlyHeld(WindowId.ALL, WindowMoveDirection.DOWN)
    val isUpHeld = car.windows.isDirectlyHeld(WindowId.ALL, WindowMoveDirection.UP)
    val isRestoreHeld = car.windows.isDirectlyHeld(WindowId.ALL, WindowMoveDirection.RESTORE)

    val positions = listOf(
        car.windows.getPosition(WindowId.DRIVER),
        car.windows.getPosition(WindowId.PASSENGER),
        car.windows.getPosition(WindowId.REAR_A),
        car.windows.getPosition(WindowId.REAR_B)
    )
    val known = positions.filterNotNull()
    val subtitle = when {
        isDownHeld -> "Rolling all down…"
        isUpHeld -> "Rolling all up…"
        isRestoreHeld -> "Restoring previous positions…"
        known.isEmpty() -> "Hold Down or Up to move all four"
        known.all { it == 0 } -> "All closed"
        known.all { it == 100 } -> "All fully open"
        else -> {
            val openCount = known.count { it > 0 }
            "$openCount of ${known.size} open"
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .glassEffect(cornerRadius = 24.dp, alpha = 0.1f),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "All Windows",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isDownHeld || isUpHeld || isRestoreHeld) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HoldWindowButton(
                    label = "Down",
                    icon = Icons.Default.KeyboardArrowDown,
                    isActive = isDownHeld,
                    onPressStart = { onStartMove(WindowMoveDirection.DOWN) },
                    onPressEnd = onStopMove,
                    modifier = Modifier.weight(1f)
                )
                HoldWindowButton(
                    label = "Up",
                    icon = Icons.Default.KeyboardArrowUp,
                    isActive = isUpHeld,
                    onPressStart = { onStartMove(WindowMoveDirection.UP) },
                    onPressEnd = onStopMove,
                    modifier = Modifier.weight(1f)
                )
            }

            HoldWindowButton(
                label = "Restore",
                icon = Icons.Default.Restore,
                isActive = isRestoreHeld,
                onPressStart = { onStartMove(WindowMoveDirection.RESTORE) },
                onPressEnd = onStopMove,
                modifier = Modifier.fillMaxWidth(),
                compact = true
            )
        }
    }
}

@Composable
private fun WindowControlCard(
    windowId: WindowId,
    position: Int?,
    positionText: String,
    moveDirection: WindowMoveDirection,
    isFront: Boolean,
    mirrored: Boolean,
    onStartMove: (WindowMoveDirection) -> Unit,
    onStopMove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val subtitle = when (moveDirection) {
        WindowMoveDirection.DOWN -> "Rolling down…"
        WindowMoveDirection.UP -> "Rolling up…"
        WindowMoveDirection.RESTORE -> "Restoring…"
        WindowMoveDirection.STOP -> positionText
    }

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .glassEffect(cornerRadius = 24.dp, alpha = 0.1f),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = windowId.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (moveDirection != WindowMoveDirection.STOP) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            WindowGraphic(
                positionPercent = position,
                moveDirection = moveDirection,
                isFront = isFront,
                mirrored = mirrored,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HoldWindowButton(
                    label = "Down",
                    icon = Icons.Default.KeyboardArrowDown,
                    isActive = moveDirection == WindowMoveDirection.DOWN,
                    onPressStart = { onStartMove(WindowMoveDirection.DOWN) },
                    onPressEnd = onStopMove,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
                HoldWindowButton(
                    label = "Up",
                    icon = Icons.Default.KeyboardArrowUp,
                    isActive = moveDirection == WindowMoveDirection.UP,
                    onPressStart = { onStartMove(WindowMoveDirection.UP) },
                    onPressEnd = onStopMove,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WindowGraphic(
    positionPercent: Int?,
    moveDirection: WindowMoveDirection,
    isFront: Boolean,
    mirrored: Boolean,
    modifier: Modifier = Modifier
) {
    val targetOpenFraction = (positionPercent ?: 0).coerceIn(0, 100) / 100f
    val animatedOpenFraction by animateFloatAsState(
        targetValue = targetOpenFraction,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "windowOpenFraction"
    )
    val activeGlowAlpha by animateFloatAsState(
        targetValue = if (moveDirection != WindowMoveDirection.STOP) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "windowMoveGlow"
    )

    val frameColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
    val doorPanelFill = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val apertureBg = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    val primaryColor = MaterialTheme.colorScheme.primary
    val hasData = positionPercent != null

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val padX = w * 0.08f
            val topY = h * 0.08f
            val sillY = h * 0.68f
            val bottomY = h * 0.94f
            val leftX = padX
            val rightX = w - padX
            val spanW = rightX - leftX

            // Shape the upper door window frame: front windows slope at the A-pillar, rear windows at the C-pillar
            val slopeInset = spanW * (if (isFront) 0.28f else 0.20f)
            val slopeOnLeft = if (isFront) !mirrored else mirrored

            val topLeftX = if (slopeOnLeft) leftX + slopeInset else leftX + spanW * 0.04f
            val topRightX = if (slopeOnLeft) rightX - spanW * 0.04f else rightX - slopeInset

            val aperturePath = Path().apply {
                moveTo(leftX, sillY)
                lineTo(topLeftX, topY)
                lineTo(topRightX, topY)
                lineTo(rightX, sillY)
                close()
            }

            // Dark interior cavity behind glass
            drawPath(path = aperturePath, color = apertureBg)

            // Animated glass pane clipped to the window aperture
            val apertureHeight = sillY - topY
            val glassTopY = topY + apertureHeight * animatedOpenFraction

            clipPath(aperturePath) {
                if (hasData) {
                    val glassHeight = (sillY - glassTopY).coerceAtLeast(0f)
                    if (glassHeight > 0.5f) {
                        // Tinted glass fill
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    WindowGlassTint.copy(alpha = 0.42f),
                                    WindowGlassTint.copy(alpha = 0.22f)
                                ),
                                startY = glassTopY,
                                endY = sillY
                            ),
                            topLeft = Offset(leftX, glassTopY),
                            size = Size(spanW, glassHeight)
                        )

                        // Diagonal glass sheen streaks that slide down with the pane
                        val streakOffsetY = apertureHeight * animatedOpenFraction
                        val streak1 = Path().apply {
                            moveTo(leftX + spanW * 0.22f, topY + streakOffsetY)
                            lineTo(leftX + spanW * 0.36f, topY + streakOffsetY)
                            lineTo(leftX + spanW * 0.18f, sillY + streakOffsetY)
                            lineTo(leftX + spanW * 0.08f, sillY + streakOffsetY)
                            close()
                        }
                        val streak2 = Path().apply {
                            moveTo(leftX + spanW * 0.44f, topY + streakOffsetY)
                            lineTo(leftX + spanW * 0.50f, topY + streakOffsetY)
                            lineTo(leftX + spanW * 0.34f, sillY + streakOffsetY)
                            lineTo(leftX + spanW * 0.28f, sillY + streakOffsetY)
                            close()
                        }
                        drawPath(streak1, color = WindowGlassHighlight.copy(alpha = 0.22f))
                        drawPath(streak2, color = WindowGlassHighlight.copy(alpha = 0.14f))

                        // Crisp top edge of the glass pane (highlights in primary color while moving)
                        val edgeColor = if (activeGlowAlpha > 0.01f) {
                            primaryColor
                        } else {
                            WindowGlassHighlight.copy(alpha = 0.85f)
                        }
                        drawLine(
                            color = edgeColor,
                            start = Offset(leftX, glassTopY + 1.5.dp.toPx()),
                            end = Offset(rightX, glassTopY + 1.5.dp.toPx()),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                } else {
                    // Unknown position: subtle translucent glass wash
                    drawRect(
                        color = WindowGlassTint.copy(alpha = 0.10f),
                        topLeft = Offset(leftX, topY),
                        size = Size(spanW, apertureHeight)
                    )
                }
            }

            // Outer window frame stroke
            drawPath(
                path = aperturePath,
                color = if (activeGlowAlpha > 0.01f) {
                    primaryColor.copy(alpha = 0.55f + 0.45f * activeGlowAlpha)
                } else {
                    frameColor
                },
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Lower door body panel below the windowsill
            val doorBodyTop = sillY
            val doorBodyHeight = bottomY - sillY
            drawRoundRect(
                color = doorPanelFill,
                topLeft = Offset(leftX, doorBodyTop),
                size = Size(spanW, doorBodyHeight),
                cornerRadius = CornerRadius(6.dp.toPx())
            )
            drawRoundRect(
                color = frameColor.copy(alpha = 0.7f),
                topLeft = Offset(leftX, doorBodyTop),
                size = Size(spanW, doorBodyHeight),
                cornerRadius = CornerRadius(6.dp.toPx()),
                style = Stroke(width = 2.dp.toPx())
            )

            // Subtle door handle accent on the panel
            val handleWidth = spanW * 0.20f
            val handleX = if (mirrored) leftX + spanW * 0.14f else rightX - spanW * 0.14f - handleWidth
            val handleY = doorBodyTop + doorBodyHeight * 0.42f
            drawLine(
                color = frameColor.copy(alpha = 0.55f),
                start = Offset(handleX, handleY),
                end = Offset(handleX + handleWidth, handleY),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HoldWindowButton(
    label: String,
    icon: ImageVector,
    isActive: Boolean,
    onPressStart: () -> Unit,
    onPressEnd: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    var isPressed by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val highlighted = isPressed || isActive

    val scale by animateFloatAsState(
        targetValue = if (highlighted) 0.95f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "holdWindowScale"
    )
    val containerColor by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "holdWindowContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (highlighted) {
            Color.White
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "holdWindowContent"
    )

    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .height(if (compact) 46.dp else 52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(containerColor)
            .border(
                width = 1.dp,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                },
                shape = shape
            )
            .pointerInput(label) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isPressed = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPressStart()
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        isPressed = false
                        onPressEnd()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(if (compact) 18.dp else 20.dp)
            )
            Text(
                text = label,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

@Preview(name = "Window Cards (Dark)")
@Composable
private fun WindowCardsPreview() {
    BLEControlTheme(darkTheme = true, dynamicColor = false) {
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WindowControlCard(
                windowId = WindowId.DRIVER,
                position = 45,
                positionText = "45% open",
                moveDirection = WindowMoveDirection.DOWN,
                isFront = true,
                mirrored = false,
                onStartMove = {},
                onStopMove = {},
                modifier = Modifier.weight(1f)
            )
            WindowControlCard(
                windowId = WindowId.PASSENGER,
                position = 0,
                positionText = "Closed",
                moveDirection = WindowMoveDirection.STOP,
                isFront = true,
                mirrored = true,
                onStartMove = {},
                onStopMove = {},
                modifier = Modifier.weight(1f)
            )
        }
    }
}
