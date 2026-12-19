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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
    val dotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f)
    val colorSpec = if (reducedMotion) snap() else tween<Color>(durationMillis = 480, easing = FastOutSlowInEasing)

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

    // Keep State objects un-delegated so Canvas reads them in the draw phase (zero recompositions/frame).
    val blob1State: State<Float>
    val blob2State: State<Float>
    val scaleState: State<Float>
    if (reducedMotion) {
        blob1State = remember { mutableFloatStateOf(0.4f) }
        blob2State = remember { mutableFloatStateOf(1.2f) }
        scaleState = remember { mutableFloatStateOf(1.05f) }
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "WrappedBackground")
        blob1State = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "blob1"
        )
        blob2State = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(22000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "blob2"
        )
        scaleState = infiniteTransition.animateFloat(
            initialValue = 0.98f,
            targetValue = 1.16f,
            animationSpec = infiniteRepeatable(
                animation = tween(9000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scale"
        )
    }

    val blobAlphaMultiplier = if (isPureBlack) 0.65f else 1f
    val blob1Colors = remember(animatedAccent, blobAlphaMultiplier) {
        listOf(animatedAccent.copy(alpha = 0.26f * blobAlphaMultiplier), Color.Transparent)
    }
    val blob2Colors = remember(animatedSecondary, blobAlphaMultiplier) {
        listOf(animatedSecondary.copy(alpha = 0.20f * blobAlphaMultiplier), Color.Transparent)
    }
    val blob3Colors = remember(animatedAccent, blobAlphaMultiplier) {
        listOf(animatedAccent.copy(alpha = 0.12f * blobAlphaMultiplier), Color.Transparent)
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
                val dotSpacing = 40f
                for (x in 0..(widthPx / dotSpacing).toInt()) {
                    for (y in 0..(heightPx / dotSpacing).toInt()) {
                        points.add(Offset(x * dotSpacing, y * dotSpacing))
                    }
                }
            }
            points
        }

        // Animated gradient blobs drawn in their own Canvas so the dot grid stays static on the GPU.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val b1 = blob1State.value
            val b2 = blob2State.value
            val sc = scaleState.value

            val b1X = width * 0.3f + sin(b1) * width * 0.16f
            val b1Y = height * 0.2f + cos(b1) * height * 0.08f
            val b1Radius = width * 0.8f * sc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = blob1Colors,
                    center = Offset(b1X, b1Y),
                    radius = b1Radius
                ),
                radius = b1Radius,
                center = Offset(b1X, b1Y)
            )

            val b2X = width * 0.7f + cos(b2) * width * 0.16f
            val b2Y = height * 0.8f + sin(b2) * height * 0.08f
            val b2Radius = width * 0.85f * sc
            drawCircle(
                brush = Brush.radialGradient(
                    colors = blob2Colors,
                    center = Offset(b2X, b2Y),
                    radius = b2Radius
                ),
                radius = b2Radius,
                center = Offset(b2X, b2Y)
            )

            val b3Radius = width * 0.55f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = blob3Colors,
                    center = Offset(width * 0.1f, height * 0.9f),
                    radius = b3Radius
                ),
                radius = b3Radius,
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
