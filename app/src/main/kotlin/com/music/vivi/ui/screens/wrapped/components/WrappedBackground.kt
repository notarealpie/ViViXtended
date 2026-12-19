/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.music.vivi.ui.screens.wrapped.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import com.music.vivi.ui.theme.LocalPureBlack
import com.music.vivi.ui.utils.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedBackground(
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.tertiary,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val reducedMotion = rememberReducedMotion()
    val isPureBlack = LocalPureBlack.current
    val baseColor = if (isPureBlack) Color.Black else MaterialTheme.colorScheme.surface
    val dotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.045f)
    val colorSpec = if (reducedMotion) snap() else tween<Color>(durationMillis = 520, easing = FastOutSlowInEasing)

    val animatedBase by animateColorAsState(
        targetValue = baseColor,
        animationSpec = colorSpec,
        label = "wrappedBase"
    )
    val animatedAccent by animateColorAsState(
        targetValue = accentColor,
        animationSpec = colorSpec,
        label = "wrappedAccent"
    )
    val animatedSecondary by animateColorAsState(
        targetValue = secondaryColor,
        animationSpec = colorSpec,
        label = "wrappedSecondary"
    )

    val blob1Offset: Float
    val blob2Offset: Float
    val scale: Float
    if (reducedMotion) {
        blob1Offset = 0.4f
        blob2Offset = 1.2f
        scale = 1.05f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "WrappedBackground")
        val animBlob1 by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(15000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "blob1"
        )
        val animBlob2 by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "blob2"
        )
        val animScale by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 1.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(8000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scale"
        )
        blob1Offset = animBlob1
        blob2Offset = animBlob2
        scale = animScale
    }

    val blobAlphaMultiplier = if (isPureBlack) 0.7f else 1f
    val blob1Colors = remember(animatedAccent, blobAlphaMultiplier) {
        listOf(animatedAccent.copy(alpha = 0.30f * blobAlphaMultiplier), Color.Transparent)
    }
    val blob2Colors = remember(animatedSecondary, blobAlphaMultiplier) {
        listOf(animatedSecondary.copy(alpha = 0.22f * blobAlphaMultiplier), Color.Transparent)
    }
    val blob3Colors = remember(animatedAccent, blobAlphaMultiplier) {
        listOf(animatedAccent.copy(alpha = 0.14f * blobAlphaMultiplier), Color.Transparent)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(animatedBase)
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        val dotPoints = remember(widthPx, heightPx) {
            val points = ArrayList<Offset>()
            if (widthPx > 0 && heightPx > 0) {
                val dotSpacing = 36f
                for (x in 0..(widthPx / dotSpacing).toInt()) {
                    for (y in 0..(heightPx / dotSpacing).toInt()) {
                        points.add(Offset(x * dotSpacing, y * dotSpacing))
                    }
                }
            }
            points
        }

        // Animated gradient blobs drawn separately so the dot grid is not re-uploaded every frame.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            val b1X = width * 0.3f + sin(blob1Offset) * width * 0.18f
            val b1Y = height * 0.2f + cos(blob1Offset) * height * 0.08f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = blob1Colors,
                    center = Offset(b1X, b1Y),
                    radius = width * 0.8f * scale
                ),
                radius = width * 0.8f * scale,
                center = Offset(b1X, b1Y)
            )

            val b2X = width * 0.7f + cos(blob2Offset) * width * 0.18f
            val b2Y = height * 0.8f + sin(blob2Offset) * height * 0.08f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = blob2Colors,
                    center = Offset(b2X, b2Y),
                    radius = width * 0.9f * scale
                ),
                radius = width * 0.9f * scale,
                center = Offset(b2X, b2Y)
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = blob3Colors,
                    center = Offset(width * 0.1f, height * 0.9f),
                    radius = width * 0.6f
                ),
                radius = width * 0.6f,
                center = Offset(width * 0.1f, height * 0.9f)
            )
        }

        if (dotPoints.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawPoints(
                    points = dotPoints,
                    pointMode = PointMode.Points,
                    color = dotColor,
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            content()
        }
    }
}
