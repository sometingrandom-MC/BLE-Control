package com.samstechlab.blecontrol

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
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

private val SeatHeatRed = Color(0xFFE53935)
private val SeatHeatGlow = Color(0xFFFF5252)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeatsScreen(car: Car) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Always send stop if the user leaves the Seats screen or backgrounds the app
    DisposableEffect(car, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                car.seatMove.stopMove()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            car.seatMove.stopMove()
        }
    }

    val isHeatSending = car.seatHeat.isSending()
    val statusText = car.seatMove.getLastStatus() ?: car.seatHeat.getLastSendStatus()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        "Seats",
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
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 160.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StaggeredEntrance(index = 0) {
                UnifiedSeatCard(
                    title = SeatId.DRIVER.label,
                    heatLevel = car.seatHeat.getDriver(),
                    heatEnabled = !isHeatSending,
                    moveDirection = if (car.seatMove.getActiveSeat() == SeatId.DRIVER) {
                        car.seatMove.getActiveDirection()
                    } else {
                        SeatMoveDirection.STOP
                    },
                    onCycleHeat = { car.seatHeat.cycleDriver() },
                    onStartMove = { dir -> car.seatMove.startMove(SeatId.DRIVER, dir) },
                    onStopMove = { car.seatMove.stopMove(SeatId.DRIVER) }
                )
            }

            StaggeredEntrance(index = 1) {
                UnifiedSeatCard(
                    title = SeatId.PASSENGER.label,
                    heatLevel = car.seatHeat.getPassenger(),
                    heatEnabled = !isHeatSending,
                    moveDirection = if (car.seatMove.getActiveSeat() == SeatId.PASSENGER) {
                        car.seatMove.getActiveDirection()
                    } else {
                        SeatMoveDirection.STOP
                    },
                    onCycleHeat = { car.seatHeat.cyclePassenger() },
                    onStartMove = { dir -> car.seatMove.startMove(SeatId.PASSENGER, dir) },
                    onStopMove = { car.seatMove.stopMove(SeatId.PASSENGER) }
                )
            }

            if (statusText != null) {
                val isError = statusText.startsWith("ERR", ignoreCase = true) ||
                    statusText.equals("Not connected", ignoreCase = true)
                val isMoving = statusText.startsWith("MOVING", ignoreCase = true)
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isMoving) FontWeight.SemiBold else FontWeight.Normal,
                    color = when {
                        isError -> MaterialTheme.colorScheme.error
                        isMoving -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun UnifiedSeatCard(
    title: String,
    heatLevel: SeatHeatLevel,
    heatEnabled: Boolean,
    moveDirection: SeatMoveDirection,
    onCycleHeat: () -> Unit,
    onStartMove: (SeatMoveDirection) -> Unit,
    onStopMove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val heatActive = heatLevel != SeatHeatLevel.OFF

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header: seat name + cycling heated seat button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    val subtitle = when {
                        moveDirection == SeatMoveDirection.FORWARD -> "Moving forward"
                        moveDirection == SeatMoveDirection.BACKWARD -> "Moving backward"
                        heatActive -> "Seat heat: ${heatLevel.label}"
                        else -> "Hold arrows to adjust"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            moveDirection != SeatMoveDirection.STOP -> MaterialTheme.colorScheme.primary
                            heatActive -> SeatHeatRed
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                SeatHeatCycleButton(
                    level = heatLevel,
                    enabled = heatEnabled,
                    onClick = onCycleHeat
                )
            }

            // Large seat graphic with squiggly red heat lines (max 2)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp),
                contentAlignment = Alignment.Center
            ) {
                SeatGraphic(
                    heatLevel = heatLevel,
                    moveDirection = moveDirection,
                    modifier = Modifier.size(width = 210.dp, height = 148.dp)
                )
            }

            // Hold-to-move Backward / Forward buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HoldMoveButton(
                    label = "Backward",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    isActive = moveDirection == SeatMoveDirection.BACKWARD,
                    onPressStart = { onStartMove(SeatMoveDirection.BACKWARD) },
                    onPressEnd = onStopMove,
                    modifier = Modifier.weight(1f)
                )

                HoldMoveButton(
                    label = "Forward",
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    isActive = moveDirection == SeatMoveDirection.FORWARD,
                    onPressStart = { onStartMove(SeatMoveDirection.FORWARD) },
                    onPressEnd = onStopMove,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SeatHeatCycleButton(
    level: SeatHeatLevel,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val isActive = level != SeatHeatLevel.OFF
    val litBars = when (level) {
        SeatHeatLevel.OFF -> 0
        SeatHeatLevel.LOW -> 1
        SeatHeatLevel.HIGH -> 2
    }
    val label = when (level) {
        SeatHeatLevel.OFF -> "Heat"
        SeatHeatLevel.LOW -> "Heat · Low"
        SeatHeatLevel.HIGH -> "Heat · High"
    }

    val buttonContent: @Composable () -> Unit = {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Whatshot,
                contentDescription = "Cycle seat heat",
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(2) { index ->
                    val lit = index < litBars
                    Box(
                        modifier = Modifier
                            .size(width = 6.dp, height = 6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                when {
                                    isActive && lit -> Color.White
                                    isActive -> Color.White.copy(alpha = 0.35f)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                }
                            )
                    )
                }
            }
        }
    }

    if (isActive) {
        Button(
            onClick = onClick,
            enabled = enabled,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SeatHeatRed,
                contentColor = Color.White
            )
        ) {
            buttonContent()
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        ) {
            buttonContent()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SeatGraphic(
    heatLevel: SeatHeatLevel,
    moveDirection: SeatMoveDirection,
    modifier: Modifier = Modifier
) {
    val seatShiftX by animateDpAsState(
        targetValue = when (moveDirection) {
            SeatMoveDirection.FORWARD -> 12.dp
            SeatMoveDirection.BACKWARD -> (-12).dp
            SeatMoveDirection.STOP -> 0.dp
        },
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "seatShiftX"
    )

    val line1Alpha by animateFloatAsState(
        targetValue = if (heatLevel == SeatHeatLevel.LOW || heatLevel == SeatHeatLevel.HIGH) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "heatLine1Alpha"
    )
    val line2Alpha by animateFloatAsState(
        targetValue = if (heatLevel == SeatHeatLevel.HIGH) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "heatLine2Alpha"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = when (heatLevel) {
            SeatHeatLevel.OFF -> 0f
            SeatHeatLevel.LOW -> 0.18f
            SeatHeatLevel.HIGH -> 0.34f
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "heatGlowAlpha"
    )

    val seatFillColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val seatStrokeColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
    val railColor = if (moveDirection != SeatMoveDirection.STOP) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = 3.dp.toPx()

        // Slide rail along the bottom (stationary reference)
        val railY = h * 0.90f
        val railStartX = w * 0.12f
        val railEndX = w * 0.88f
        drawLine(
            color = railColor,
            start = Offset(railStartX, railY),
            end = Offset(railEndX, railY),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Small rail end ticks
        drawLine(
            color = railColor,
            start = Offset(railStartX, railY - 4.dp.toPx()),
            end = Offset(railStartX, railY + 4.dp.toPx()),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = railColor,
            start = Offset(railEndX, railY - 4.dp.toPx()),
            end = Offset(railEndX, railY + 4.dp.toPx()),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Translate the seat body + heat waves smoothly when adjusting forward/backward
        translate(left = seatShiftX.toPx()) {
            // Soft red heat glow over the seat cushion & lower backrest
            if (glowAlpha > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            SeatHeatGlow.copy(alpha = glowAlpha),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.52f, h * 0.56f),
                        radius = w * 0.34f
                    ),
                    radius = w * 0.34f,
                    center = Offset(w * 0.52f, h * 0.56f)
                )
            }

            // Headrest (tilted slightly backward)
            val headrestCenter = Offset(w * 0.25f, h * 0.16f)
            rotate(degrees = -16f, pivot = headrestCenter) {
                val hrWidth = w * 0.11f
                val hrHeight = h * 0.20f
                val hrTopLeft = Offset(
                    headrestCenter.x - hrWidth / 2f,
                    headrestCenter.y - hrHeight / 2f
                )
                drawRoundRect(
                    color = seatFillColor,
                    topLeft = hrTopLeft,
                    size = Size(hrWidth, hrHeight),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
                drawRoundRect(
                    color = seatStrokeColor,
                    topLeft = hrTopLeft,
                    size = Size(hrWidth, hrHeight),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    style = Stroke(width = strokePx)
                )
            }

            // Headrest post
            drawLine(
                color = seatStrokeColor,
                start = Offset(w * 0.275f, h * 0.26f),
                end = Offset(w * 0.295f, h * 0.33f),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )

            // Main sculpted seat profile (backrest + seat cushion)
            val seatPath = Path().apply {
                // Start at top-left of backrest
                moveTo(w * 0.24f, h * 0.34f)
                // Top rounded shoulder of backrest
                quadraticTo(w * 0.31f, h * 0.31f, w * 0.36f, h * 0.36f)
                // Front face of backrest angling down to seat pan
                lineTo(w * 0.45f, h * 0.64f)
                // Inner crease to top of seat cushion
                quadraticTo(w * 0.47f, h * 0.68f, w * 0.52f, h * 0.68f)
                // Top of seat cushion extending forward (right)
                lineTo(w * 0.76f, h * 0.68f)
                // Rounded front knee bolster
                quadraticTo(w * 0.84f, h * 0.68f, w * 0.84f, h * 0.76f)
                quadraticTo(w * 0.84f, h * 0.82f, w * 0.76f, h * 0.82f)
                // Bottom of seat cushion back to rear base
                lineTo(w * 0.39f, h * 0.82f)
                // Rounded lower-rear heel of backrest
                quadraticTo(w * 0.33f, h * 0.82f, w * 0.31f, h * 0.75f)
                // Rear spine of backrest up to top-left
                lineTo(w * 0.22f, h * 0.41f)
                quadraticTo(w * 0.205f, h * 0.36f, w * 0.24f, h * 0.34f)
                close()
            }

            drawPath(path = seatPath, color = seatFillColor)
            drawPath(
                path = seatPath,
                color = seatStrokeColor,
                style = Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Seat base mounting legs down to the rail
            drawLine(
                color = seatStrokeColor,
                start = Offset(w * 0.44f, h * 0.82f),
                end = Offset(w * 0.42f, railY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            drawLine(
                color = seatStrokeColor,
                start = Offset(w * 0.70f, h * 0.82f),
                end = Offset(w * 0.72f, railY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )

            // Squiggly red heat lines (max 2): 1 for Low, 2 for High
            val waveTopY = h * 0.32f
            val waveBottomY = h * 0.61f
            val waveAmp = 5.5.dp.toPx()

            fun drawSquigglyLine(centerX: Float, alpha: Float) {
                if (alpha <= 0.01f) return
                val span = waveBottomY - waveTopY
                val wavePath = Path().apply {
                    moveTo(centerX, waveBottomY)
                    cubicTo(
                        centerX + waveAmp, waveBottomY - span * 0.18f,
                        centerX - waveAmp, waveBottomY - span * 0.36f,
                        centerX, waveBottomY - span * 0.50f
                    )
                    cubicTo(
                        centerX + waveAmp, waveBottomY - span * 0.66f,
                        centerX - waveAmp, waveBottomY - span * 0.84f,
                        centerX, waveTopY
                    )
                }
                // Soft outer glow stroke
                drawPath(
                    path = wavePath,
                    color = SeatHeatGlow.copy(alpha = alpha * 0.35f),
                    style = Stroke(
                        width = 8.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                // Crisp red squiggly line
                drawPath(
                    path = wavePath,
                    color = SeatHeatRed.copy(alpha = alpha),
                    style = Stroke(
                        width = 3.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            if (heatLevel == SeatHeatLevel.LOW) {
                // 1 centered squiggly red line for Low
                drawSquigglyLine(centerX = w * 0.60f, alpha = line1Alpha)
            } else {
                // 2 squiggly red lines for High (fading smoothly when toggling)
                drawSquigglyLine(centerX = w * 0.54f, alpha = line1Alpha)
                drawSquigglyLine(centerX = w * 0.67f, alpha = line2Alpha)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HoldMoveButton(
    label: String,
    icon: ImageVector,
    isActive: Boolean,
    onPressStart: () -> Unit,
    onPressEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPressed by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val highlighted = isPressed || isActive

    val scale by animateFloatAsState(
        targetValue = if (highlighted) 0.96f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "holdMoveScale"
    )
    val containerColor by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "holdMoveContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (highlighted) {
            Color.White
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "holdMoveContent"
    )

    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .height(56.dp)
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

@Preview(name = "Unified Seat Cards (Dark)")
@Composable
private fun UnifiedSeatCardsPreview() {
    BLEControlTheme(darkTheme = true, dynamicColor = false) {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            UnifiedSeatCard(
                title = "Driver Seat",
                heatLevel = SeatHeatLevel.HIGH,
                heatEnabled = true,
                moveDirection = SeatMoveDirection.FORWARD,
                onCycleHeat = {},
                onStartMove = {},
                onStopMove = {}
            )
            UnifiedSeatCard(
                title = "Passenger Seat",
                heatLevel = SeatHeatLevel.LOW,
                heatEnabled = true,
                moveDirection = SeatMoveDirection.STOP,
                onCycleHeat = {},
                onStartMove = {},
                onStopMove = {}
            )
        }
    }
}
