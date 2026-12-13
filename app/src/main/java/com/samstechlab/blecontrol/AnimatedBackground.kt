package com.samstechlab.blecontrol

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Composable
fun AnimatedBackground(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "background")

    // Defer state reads to draw phase to avoid recomposing every frame
    val t1 = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "t1"
    )
    val t2 = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(25000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "t2"
    )
    val t3 = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(30000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "t3"
    )

    val surfaceColor = MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    val secondaryColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)
    val tertiaryColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.08f)

    Spacer(
        modifier = modifier
            .drawWithCache {
                val r1 = size.maxDimension * 0.8f
                val r2 = size.maxDimension * 0.9f
                val r3 = size.maxDimension * 0.7f
                val brush1 = Brush.radialGradient(
                    colors = listOf(primaryColor, Color.Transparent),
                    center = Offset.Zero,
                    radius = r1
                )
                val brush2 = Brush.radialGradient(
                    colors = listOf(secondaryColor, Color.Transparent),
                    center = Offset.Zero,
                    radius = r2
                )
                val brush3 = Brush.radialGradient(
                    colors = listOf(tertiaryColor, Color.Transparent),
                    center = Offset.Zero,
                    radius = r3
                )

                onDrawBehind {
                    val v1 = t1.value
                    val v2 = t2.value
                    val v3 = t3.value

                    drawRect(color = surfaceColor)

                    // Blob 1
                    drawContext.transform.translate(v1 * size.width, v2 * size.height)
                    drawCircle(brush = brush1, center = Offset.Zero, radius = r1)
                    drawContext.transform.translate(-v1 * size.width, -v2 * size.height)

                    // Blob 2
                    val x2 = (1 - v2) * size.width
                    val y2 = v3 * size.height
                    drawContext.transform.translate(x2, y2)
                    drawCircle(brush = brush2, center = Offset.Zero, radius = r2)
                    drawContext.transform.translate(-x2, -y2)

                    // Blob 3
                    val x3 = v3 * size.width
                    val y3 = (1 - v1) * size.height
                    drawContext.transform.translate(x3, y3)
                    drawCircle(brush = brush3, center = Offset.Zero, radius = r3)
                    drawContext.transform.translate(-x3, -y3)
                }
            }
    )
}
