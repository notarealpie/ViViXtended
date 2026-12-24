/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.components

import android.graphics.Matrix
import android.graphics.Path as AndroidPath
import android.graphics.RectF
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.lerp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.toPath
import com.music.vivi.ui.theme.LocalPureBlack
import com.music.vivi.ui.utils.rememberReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-bleed Material 3 Expressive chapter backdrop with luminous multi-stop gradients
 * and oversized morphing [MaterialShapes] that drift with pager parallax.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedBackground(
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.tertiary,
    tertiaryColor: Color = MaterialTheme.colorScheme.secondary,
    pagerPositionProvider: () -> Float = { 0f },
    content: @Composable BoxScope.() -> Unit = {},
) {
    val reducedMotion = rememberReducedMotion()
    val isPureBlack = LocalPureBlack.current
    val scheme = MaterialTheme.colorScheme
    val colorSpec = if (reducedMotion) snap() else tween<Color>(durationMillis = 520, easing = FastOutSlowInEasing)

    val topTarget = if (isPureBlack) {
        Color.Black
    } else {
        lerp(scheme.primaryContainer, accentColor, 0.36f)
    }
    val midTarget = if (isPureBlack) {
        lerp(Color.Black, accentColor, 0.16f)
    } else {
        lerp(scheme.surfaceContainerHigh, secondaryColor, 0.28f)
    }
    val bottomTarget = if (isPureBlack) {
        Color.Black
    } else {
        lerp(scheme.tertiaryContainer, tertiaryColor, 0.34f)
    }

    val animatedTop by animateColorAsState(topTarget, colorSpec, label = "wrappedTop")
    val animatedMid by animateColorAsState(midTarget, colorSpec, label = "wrappedMid")
    val animatedBottom by animateColorAsState(bottomTarget, colorSpec, label = "wrappedBottom")
    val animatedAccent by animateColorAsState(accentColor, colorSpec, label = "wrappedAccent")
    val animatedSecondary by animateColorAsState(secondaryColor, colorSpec, label = "wrappedSecondary")
    val animatedTertiary by animateColorAsState(tertiaryColor, colorSpec, label = "wrappedTertiary")

    val morphTop = remember {
        Morph(start = MaterialShapes.SoftBurst, end = MaterialShapes.Cookie12Sided)
    }
    val morphBottom = remember {
        Morph(start = MaterialShapes.Clover8Leaf, end = MaterialShapes.Puffy)
    }
    val morphCenter = remember {
        Morph(start = MaterialShapes.Cookie6Sided, end = MaterialShapes.Sunny)
    }

    // Reused scratch objects so draw-phase updates allocate zero geometry buffers per frame.
    val scratchAndroidPath = remember { AndroidPath() }
    val scratchBounds = remember { RectF() }
    val scratchMatrix = remember { Matrix() }

    val morphWave: State<Float>
    val slowSpin: State<Float>
    val orbit: State<Float>
    if (reducedMotion) {
        morphWave = remember { mutableFloatStateOf(0.25f) }
        slowSpin = remember { mutableFloatStateOf(12f) }
        orbit = remember { mutableFloatStateOf(0.4f) }
    } else {
        val transition = rememberInfiniteTransition(label = "WrappedAmbientMorph")
        morphWave = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 8_500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "morphWave",
        )
        slowSpin = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 48_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "slowSpin",
        )
        orbit = transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "orbit",
        )
    }

    val shapeAlphaScale = if (isPureBlack) 0.62f else 1f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(animatedMid),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val pagePos = pagerPositionProvider()
            val parallaxX = (pagePos * 0.22f)
            val m = morphWave.value
            val spin = slowSpin.value
            val angle = orbit.value

            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(animatedTop, animatedMid, animatedBottom),
                    start = Offset(0f, 0f),
                    end = Offset(w, h),
                ),
            )

            // Upper-right oversized morphing burst
            val topSize = w * 1.18f
            val topCx = w * 0.88f + sin(angle) * w * 0.06f - ((parallaxX % 1f) * w * 0.16f)
            val topCy = h * 0.10f + cos(angle) * h * 0.03f
            drawTransformedMorph(
                morph = morphTop,
                progress = m,
                centerX = topCx,
                centerY = topCy,
                diameter = topSize,
                rotationDegrees = spin * 0.65f,
                color = animatedAccent.copy(alpha = 0.34f * shapeAlphaScale),
                androidPath = scratchAndroidPath,
                bounds = scratchBounds,
                matrix = scratchMatrix,
            )

            // Lower-left layered morphing clover/puffy shape
            val botSize = w * 1.24f
            val botCx = w * 0.12f + cos(angle) * w * 0.05f + ((parallaxX % 1f) * w * 0.12f)
            val botCy = h * 0.90f + sin(angle) * h * 0.035f
            drawTransformedMorph(
                morph = morphBottom,
                progress = 1f - m,
                centerX = botCx,
                centerY = botCy,
                diameter = botSize,
                rotationDegrees = -spin * 0.45f,
                color = animatedSecondary.copy(alpha = 0.30f * shapeAlphaScale),
                androidPath = scratchAndroidPath,
                bounds = scratchBounds,
                matrix = scratchMatrix,
            )

            // Soft mid-field floating morphing accent
            val midSize = w * 0.66f
            val midCx = w * 0.22f + sin(angle + 1.4f) * w * 0.12f
            val midCy = h * 0.42f + cos(angle + 0.8f) * h * 0.05f
            drawTransformedMorph(
                morph = morphCenter,
                progress = (m * 1.15f).coerceIn(0f, 1f),
                centerX = midCx,
                centerY = midCy,
                diameter = midSize,
                rotationDegrees = spin * 0.9f + 22f,
                color = animatedTertiary.copy(alpha = 0.24f * shapeAlphaScale),
                androidPath = scratchAndroidPath,
                bounds = scratchBounds,
                matrix = scratchMatrix,
            )

            // Subtle radial lift behind the hero center so typography pops off the backdrop
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animatedAccent.copy(alpha = 0.24f * shapeAlphaScale),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.50f, h * 0.44f),
                    radius = w * 0.82f,
                ),
                radius = w * 0.82f,
                center = Offset(w * 0.50f, h * 0.44f),
            )
        }

        Box(modifier = Modifier.fillMaxSize(), content = content)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTransformedMorph(
    morph: Morph,
    progress: Float,
    centerX: Float,
    centerY: Float,
    diameter: Float,
    rotationDegrees: Float,
    color: Color,
    androidPath: AndroidPath,
    bounds: RectF,
    matrix: Matrix,
) {
    androidPath.reset()
    morph.toPath(progress = progress.coerceIn(0f, 1f), path = androidPath)
    androidPath.computeBounds(bounds, true)
    val maxSpan = maxOf(bounds.width(), bounds.height()).coerceAtLeast(0.001f)
    val scale = diameter / maxSpan
    matrix.reset()
    matrix.postTranslate(-bounds.centerX(), -bounds.centerY())
    matrix.postScale(scale, scale)
    matrix.postRotate(rotationDegrees)
    matrix.postTranslate(centerX, centerY)
    androidPath.transform(matrix)
    val composePath: Path = androidPath.asComposePath()
    drawPath(path = composePath, color = color)
}
