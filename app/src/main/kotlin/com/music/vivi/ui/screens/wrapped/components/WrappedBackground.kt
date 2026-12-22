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
    content: @Composable BoxScope.() -> Unit = {},
) {
    val reducedMotion = rememberReducedMotion()
    val isPureBlack = LocalPureBlack.current
    val baseColor = if (isPureBlack) Color.Black else MaterialTheme.colorScheme.surface
    val dotColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.045f)
    val colorSpec = if (reducedMotion) snap() else tween<Color>(durationMillis = 480, easing = FastOutSlowInEasing)

    val animatedBase by animateColorAsState(baseColor, colorSpec, label = "wrappedBase")
    val animatedAccent by animateColorAsState(accentColor, colorSpec, label = "wrappedAccent")
    val animatedSecondary by animateColorAsState(secondaryColor, colorSpec, label = "wrappedSecondary")

    // Keep State objects un-delegated so Canvas reads them only during the draw phase.
    val orbitA: State<Float>
    val orbitB: State<Float>
    val breath: State<Float>
    if (reducedMotion) {
        orbitA = remember { mutableFloatStateOf(0.5f) }
        orbitB = remember { mutableFloatStateOf(1.6f) }
        breath = remember { mutableFloatStateOf(1.04f) }
    } else {
        val transition = rememberInfiniteTransition(label = "WrappedAmbient")
        orbitA = transition.animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(tween(20_000, easing = LinearEasing), RepeatMode.Restart),
            label = "orbitA",
        )
        orbitB = transition.animateFloat(
            initialValue = 0f,
            targetValue = 2f * PI.toFloat(),
            animationSpec = infiniteRepeatable(tween(26_000, easing = LinearEasing), RepeatMode.Restart),
            label = "orbitB",
        )
        breath = transition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.14f,
            animationSpec = infiniteRepeatable(tween(9_500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "breath",
        )
    }

    val alphaScale = if (isPureBlack) 0.65f else 1f
    val primaryGlow = remember(animatedAccent, alphaScale) {
        listOf(animatedAccent.copy(alpha = 0.30f * alphaScale), Color.Transparent)
    }
    val secondaryGlow = remember(animatedSecondary, alphaScale) {
        listOf(animatedSecondary.copy(alpha = 0.24f * alphaScale), Color.Transparent)
    }
    val cornerGlow = remember(animatedAccent, alphaScale) {
        listOf(animatedAccent.copy(alpha = 0.14f * alphaScale), Color.Transparent)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(animatedBase),
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        val dotPoints = remember(widthPx, heightPx) {
            ArrayList<Offset>().apply {
                if (widthPx > 0f && heightPx > 0f) {
                    val step = 44f
                    for (x in 0..(widthPx / step).toInt()) {
                        for (y in 0..(heightPx / step).toInt()) {
                            add(Offset(x * step, y * step))
                        }
                    }
                }
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val a = orbitA.value
            val b = orbitB.value
            val s = breath.value

            val c1 = Offset(w * 0.28f + sin(a) * w * 0.18f, h * 0.22f + cos(a) * h * 0.08f)
            val r1 = w * 0.85f * s
            drawCircle(
                brush = Brush.radialGradient(primaryGlow, center = c1, radius = r1),
                radius = r1,
                center = c1,
            )

            val c2 = Offset(w * 0.74f + cos(b) * w * 0.16f, h * 0.78f + sin(b) * h * 0.09f)
            val r2 = w * 0.88f * s
            drawCircle(
                brush = Brush.radialGradient(secondaryGlow, center = c2, radius = r2),
                radius = r2,
                center = c2,
            )

            val c3 = Offset(w * 0.12f, h * 0.90f)
            val r3 = w * 0.52f
            drawCircle(
                brush = Brush.radialGradient(cornerGlow, center = c3, radius = r3),
                radius = r3,
                center = c3,
            )
        }

        if (dotPoints.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawPoints(
                    points = dotPoints,
                    pointMode = PointMode.Points,
                    color = dotColor,
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize(), content = content)
    }
}
