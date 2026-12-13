package com.samstechlab.blecontrol

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

@Composable
fun Modifier.glassEffect(
    cornerRadius: Dp = 24.dp,
    alpha: Float = 0.05f,
    color: Color = Color.Unspecified
): Modifier {
    val finalColor = if (color == Color.Unspecified) MaterialTheme.colorScheme.surfaceVariant else color

    return this
        .clip(RoundedCornerShape(cornerRadius))
        .glassEffectDrawOnly(
            cornerRadiusProvider = { cornerRadius },
            alpha = alpha,
            finalColor = finalColor
        )
}

@Composable
fun Modifier.glassEffect(
    cornerRadius: () -> Dp,
    alpha: Float = 0.05f,
    color: Color = Color.Unspecified
): Modifier {
    val finalColor = if (color == Color.Unspecified) MaterialTheme.colorScheme.surfaceVariant else color

    return this
        .graphicsLayer {
            shape = RoundedCornerShape(cornerRadius())
            clip = true
        }
        .glassEffectDrawOnly(
            cornerRadiusProvider = cornerRadius,
            alpha = alpha,
            finalColor = finalColor
        )
}

private fun Modifier.glassEffectDrawOnly(
    cornerRadiusProvider: () -> Dp,
    alpha: Float,
    finalColor: Color
): Modifier = this.drawWithCache {
    // Pre-calculate subtle noise points (square 1.5px pixels avoid expensive Vulkan circle tessellation)
    val noiseCount = (size.width * size.height / 1200).toInt().coerceAtMost(80)
    val random = Random(42)
    val noisePoints = List(noiseCount) {
        Offset(random.nextFloat() * size.width, random.nextFloat() * size.height)
    }

    val specularBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.08f),
            Color.Transparent
        ),
        start = Offset(0f, 0f),
        end = Offset(size.width, size.height)
    )

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.35f),
            Color.White.copy(alpha = 0.05f)
        ),
        start = Offset(0f, 0f),
        end = Offset(size.width, size.height)
    )

    val borderStroke = Stroke(width = 1.dp.toPx())
    val noiseColor = Color.White.copy(alpha = 0.05f)
    val tintColor = finalColor.copy(alpha = alpha)

    onDrawBehind {
        val cornerRadiusPx = cornerRadiusProvider().toPx()

        // 1. Base tint
        drawRect(color = tintColor)

        // 2. Surface specular highlight
        drawRect(brush = specularBrush)

        // 3. Subtle noise texture
        drawPoints(
            points = noisePoints,
            pointMode = PointMode.Points,
            color = noiseColor,
            strokeWidth = 2f,
            cap = StrokeCap.Butt
        )

        // 4. Border
        drawRoundRect(
            brush = borderBrush,
            cornerRadius = CornerRadius(cornerRadiusPx),
            style = borderStroke
        )
    }
}
