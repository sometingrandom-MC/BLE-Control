package com.samstechlab.blecontrol

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun Modifier.aiGlow(
    isAutoMode: Boolean,
    cornerRadius: Dp
): Modifier {
    if (!isAutoMode) return this

    val infiniteTransition = rememberInfiniteTransition(label = "glow")

    // Defer state reads to draw phase so auto-mode glow never causes recompositions
    val t1 = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "t1"
    )
    val t2 = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(11000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "t2"
    )
    val t3 = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "t3"
    )

    val pulse = infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    return this.drawWithCache {
        val cornerRadiusPx = cornerRadius.toPx()
        val strokeWidth = 2.dp.toPx()
        val stroke = Stroke(width = strokeWidth)
        val rectCornerRadius = CornerRadius(cornerRadiusPx)

        onDrawBehind {
            val v1 = t1.value
            val v2 = t2.value
            val v3 = t3.value
            val p = pulse.value

            // Blob 1: Deep Purple
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF9B72CB).copy(alpha = 0.3f),
                        Color.Transparent
                    ),
                    center = Offset(v1 * size.width, v2 * size.height),
                    radius = size.maxDimension * 0.7f
                ),
                cornerRadius = rectCornerRadius
            )
            // Blob 2: Electric Blue
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF4285F4).copy(alpha = 0.2f),
                        Color.Transparent
                    ),
                    center = Offset((1 - v2) * size.width, v3 * size.height),
                    radius = size.maxDimension * 0.8f
                ),
                cornerRadius = rectCornerRadius
            )
            // Blob 3: Cyan Accent
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF00BCD4).copy(alpha = 0.15f * p),
                        Color.Transparent
                    ),
                    center = Offset(v3 * size.width, (1 - v1) * size.height),
                    radius = size.maxDimension * 0.6f
                ),
                cornerRadius = rectCornerRadius
            )

            // Internal glowing border
            drawRoundRect(
                brush = Brush.sweepGradient(
                    colors = listOf(Color(0xFF9B72CB), Color(0xFF4285F4), Color(0xFF9B72CB)),
                    center = Offset(v2 * size.width, v1 * size.height)
                ),
                cornerRadius = rectCornerRadius,
                style = stroke,
                alpha = 0.2f
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QuickSettingTile(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    isActive: Boolean,
    isAutoMode: Boolean = false,
    isEditMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    icon: ImageVector,
    bottomContent: @Composable (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var isTouching by remember { mutableStateOf(false) }
    val isExpanded = !isEditMode && (isPressed || isTouching)
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val motionScheme = MaterialTheme.motionScheme

    val contentColor by animateColorAsState(
        targetValue = if (isActive) {
            Color.White
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "contentColor",
    )

    val scale = animateFloatAsState(
        targetValue = if (isExpanded) 1.05f else 1.0f,
        animationSpec = motionScheme.defaultSpatialSpec(),
        label = "scale"
    )

    val cornerRadius = animateDpAsState(
        targetValue = if (isExpanded) 12.dp else 24.dp,
        animationSpec = motionScheme.fastSpatialSpec(),
        label = "cornerRadius"
    )

    Box(
        modifier = modifier
            .height(112.dp)
            .graphicsLayer {
                val s = scale.value
                scaleX = s
                scaleY = s
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassEffect(
                    cornerRadius = { cornerRadius.value },
                    alpha = when {
                        isEditMode -> 1f
                        isActive -> 0.2f
                        else -> 0.1f
                    },
                    color = when {
                        isEditMode && isActive -> MaterialTheme.colorScheme.primary
                        isEditMode -> MaterialTheme.colorScheme.surfaceContainerHigh
                        isActive -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                )
                .aiGlow(isAutoMode && !isEditMode, 24.dp)
                .then(
                    if (isEditMode) {
                        Modifier
                    } else {
                        Modifier
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    isTouching = true
                                    try {
                                        waitForUpOrCancellation()
                                    } finally {
                                        isTouching = false
                                    }
                                }
                            }
                            .combinedClickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                    onClick()
                                },
                                onLongClick = onLongClick?.let {
                                    {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        it()
                                    }
                                }
                            )
                    }
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = contentColor
                )

                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        maxLines = 1
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.8f),
                        maxLines = 1
                    )
                }
            }

            if (bottomContent != null) {
                Box(
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    bottomContent()
                }
            }
        }
    }
}
