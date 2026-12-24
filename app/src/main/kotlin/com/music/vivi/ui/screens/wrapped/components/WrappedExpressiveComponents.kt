/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.music.vivi.R
import com.music.vivi.ui.component.MorphingArtworkState
import com.music.vivi.ui.component.rememberArtworkColorScheme
import com.music.vivi.ui.screens.wrapped.WrappedPage
import com.music.vivi.ui.screens.wrapped.WrappedState
import com.music.vivi.ui.theme.LocalActiveThemeColor
import com.music.vivi.ui.theme.LocalPureBlack
import com.music.vivi.ui.theme.pureBlack
import com.music.vivi.ui.utils.rememberReducedMotion
import kotlinx.coroutines.delay

object WrappedSpacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 16.dp
    val Lg = 24.dp
    val Xl = 32.dp
    val Xxl = 48.dp
}

// Vibrant expressive seeds per chapter so Wrapped feels luminous and joyful, never gloomy.
private val TimeSeed = Color(0xFFFF3D7F)
private val SongSeed = Color(0xFF00C853)
private val ArtistSeed = Color(0xFFFF6D00)
private val AlbumSeed = Color(0xFF3D5AFE)
private val PlaylistSeed = Color(0xFF00B8D4)

@Composable
private fun rememberSeedColorScheme(seed: Color, isPureBlack: Boolean): ColorScheme {
    val style = if (seed.toArgb() == 0xFF000000.toInt()) {
        PaletteStyle.Monochrome
    } else {
        PaletteStyle.Vibrant
    }
    val base = rememberDynamicColorScheme(
        seedColor = seed,
        isDark = isPureBlack,
        specVersion = ColorSpec.SpecVersion.SPEC_2025,
        style = style,
    )
    return remember(base, isPureBlack) { base.pureBlack(isPureBlack) }
}

@Composable
fun rememberWrappedPageSchemes(state: WrappedState): Map<WrappedPage, ColorScheme> {
    val brandSeed = LocalActiveThemeColor.current
    val isPureBlack = LocalPureBlack.current

    val brandScheme = rememberSeedColorScheme(brandSeed, isPureBlack)
    val timeScheme = rememberSeedColorScheme(TimeSeed, isPureBlack)
    val songFallback = rememberSeedColorScheme(SongSeed, isPureBlack)
    val artistFallback = rememberSeedColorScheme(ArtistSeed, isPureBlack)
    val albumFallback = rememberSeedColorScheme(AlbumSeed, isPureBlack)
    val playlistScheme = rememberSeedColorScheme(PlaylistSeed, isPureBlack)

    val songSchemeRaw = rememberArtworkColorScheme(state.topSong?.thumbnailUrl, songFallback)
    val artistSchemeRaw = rememberArtworkColorScheme(state.topArtist?.thumbnailUrl, artistFallback)
    val albumSchemeRaw = rememberArtworkColorScheme(state.topAlbum?.thumbnailUrl, albumFallback)

    val songScheme = remember(songSchemeRaw, isPureBlack) { songSchemeRaw.pureBlack(isPureBlack) }
    val artistScheme = remember(artistSchemeRaw, isPureBlack) { artistSchemeRaw.pureBlack(isPureBlack) }
    val albumScheme = remember(albumSchemeRaw, isPureBlack) { albumSchemeRaw.pureBlack(isPureBlack) }

    return remember(brandScheme, timeScheme, songScheme, artistScheme, albumScheme, playlistScheme) {
        mapOf(
            WrappedPage.Intro to brandScheme,
            WrappedPage.Time to timeScheme,
            WrappedPage.TopSong to songScheme,
            WrappedPage.TopSongs to songScheme,
            WrappedPage.TopArtist to artistScheme,
            WrappedPage.TopArtists to artistScheme,
            WrappedPage.TopAlbums to albumScheme,
            WrappedPage.Playlist to playlistScheme,
            WrappedPage.Recap to brandScheme,
        )
    }
}

fun wrappedGroupShape(index: Int, count: Int): Shape {
    val outer = 26.dp
    val inner = 8.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

/**
 * Staggered spring entrance animation so each chapter's pill, hero, card, and badges land rhythmically.
 */
@Composable
fun Modifier.wrappedStaggeredEntrance(
    isVisible: Boolean,
    delayMillis: Int = 0,
    reducedMotion: Boolean = rememberReducedMotion(),
    offsetYPx: Float = 42f,
    targetRotation: Float = 0f,
): Modifier {
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(isVisible, reducedMotion) {
        if (reducedMotion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (isVisible) {
            if (delayMillis > 0) delay(delayMillis.toLong())
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        } else {
            progress.snapTo(0f)
        }
    }

    return this.graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * offsetYPx
        val s = 0.93f + 0.07f * p
        scaleX = s
        scaleY = s
        rotationZ = targetRotation + (1f - p) * when {
            targetRotation > 0f -> 6f
            targetRotation < 0f -> -6f
            else -> 0f
        }
    }
}

@Composable
fun WrappedPageShell(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Center,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    topPadding: Dp = 92.dp,
    bottomPadding: Dp = 148.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(
                    start = WrappedSpacing.Lg,
                    end = WrappedSpacing.Lg,
                    top = topPadding,
                    bottom = bottomPadding,
                ),
            horizontalAlignment = horizontalAlignment,
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedChapterPill(
    label: String,
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
    badgeShape: Shape = MaterialShapes.Cookie6Sided.toShape(),
    tiltDegrees: Float = 0f,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    badgeContainerColor: Color = MaterialTheme.colorScheme.primary,
    badgeContentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Surface(
        modifier = modifier.graphicsLayer {
            if (tiltDegrees != 0f) rotationZ = tiltDegrees
        },
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.5.dp, badgeContainerColor.copy(alpha = 0.34f)),
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer { rotationZ = if (tiltDegrees >= 0f) -6f else 6f }
                    .clip(badgeShape)
                    .background(badgeContainerColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = badgeContentColor,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun WrappedArtwork(
    imageUrl: String?,
    contentDescription: String,
    shape: Shape,
    @DrawableRes fallbackIconRes: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    placeholderContainer: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    placeholderTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(placeholderContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(fallbackIconRes),
            contentDescription = null,
            tint = placeholderTint.copy(alpha = 0.55f),
            modifier = Modifier.size(size * 0.42f),
        )
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/**
 * Renders artwork clipped to a live [MorphingArtworkState] with an optional concentric
 * morphed progress perimeter hugging the shape contour.
 */
@Composable
fun WrappedMorphingArtworkFrame(
    morphState: MorphingArtworkState,
    imageUrl: String?,
    contentDescription: String,
    @DrawableRes fallbackIconRes: Int,
    size: Dp,
    progress: Float,
    modifier: Modifier = Modifier,
    trackColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
    progressColor: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = 4.dp,
    gap: Dp = 10.dp,
) {
    val density = LocalDensity.current
    val strokePx = with(density) { strokeWidth.toPx() }
    val insetPx = with(density) { (strokeWidth * 0.5f).toPx() }
    val artSize = (size - (gap + strokeWidth) * 2).coerceAtLeast(48.dp)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val perimeter = morphState.buildPerimeterPath(this.size, insetPx = insetPx)
            if (perimeter != null) {
                drawPath(
                    path = perimeter.asComposePath(),
                    color = trackColor,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
            if (progress > 0.002f) {
                val segment = morphState.buildProgressSegment(
                    size = this.size,
                    insetPx = insetPx,
                    progressFraction = progress,
                )
                if (segment != null) {
                    drawPath(
                        path = segment.asComposePath(),
                        color = progressColor,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
            }
        }
        WrappedArtwork(
            imageUrl = imageUrl,
            contentDescription = contentDescription,
            shape = morphState.shape,
            fallbackIconRes = fallbackIconRes,
            size = artSize,
            placeholderContainer = MaterialTheme.colorScheme.primaryContainer,
            placeholderTint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

/**
 * Interactive vinyl disc playback hero with concentric grooves, specular sheen,
 * rotating artwork label, and a live [CircularWavyProgressIndicator] progress ring.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedVinylDisc(
    imageUrl: String?,
    imageDescription: String,
    @DrawableRes fallbackIconRes: Int,
    isPlaying: Boolean,
    isMuted: Boolean,
    previewProgress: Float,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 236.dp,
) {
    val reducedMotion = rememberReducedMotion()
    var rotation by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, reducedMotion) {
        if (!isPlaying || reducedMotion) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    rotation = (rotation + dt * 42f) % 360f
                }
                lastNanos = frameNanos
            }
        }
    }

    val badgeCorner by animateDpAsState(
        targetValue = if (isPlaying) 14.dp else 28.dp,
        animationSpec = if (reducedMotion) snap() else spring(stiffness = Spring.StiffnessMediumLow),
        label = "vinylBadgeCorner",
    )
    val accent = MaterialTheme.colorScheme.primary
    val accentContainer = MaterialTheme.colorScheme.primaryContainer
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val strokePx = with(LocalDensity.current) { 5.dp.toPx() }
    val discStroke = remember(strokePx) { Stroke(width = strokePx, cap = StrokeCap.Round) }
    val discSize = size - 22.dp
    val labelSize = discSize * 0.50f
    val waveAmplitude = if (isPlaying && !isMuted && !reducedMotion) 1f else 0f

    Box(
        modifier = modifier
            .size(size)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(if (isMuted || !isPlaying) R.string.play else R.string.pause),
                onClick = onTogglePlay,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CircularWavyProgressIndicator(
            progress = { if (isMuted) 0f else previewProgress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxSize(),
            color = accent,
            trackColor = trackColor,
            stroke = discStroke,
            trackStroke = discStroke,
            amplitude = { waveAmplitude },
            wavelength = 22.dp,
        )

        Box(
            modifier = Modifier
                .size(discSize)
                .graphicsLayer { rotationZ = rotation },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = this.size.minDimension * 0.5f
                val center = Offset(this.size.width * 0.5f, this.size.height * 0.5f)
                // Matte dark vinyl base
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF2B2B31), Color(0xFF131317), Color(0xFF0A0A0C)),
                        center = center,
                        radius = r,
                    ),
                    radius = r,
                    center = center,
                )
                // Rotating iridescent sheen wedge
                drawCircle(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.08f to accent.copy(alpha = 0.34f),
                        0.16f to Color.White.copy(alpha = 0.20f),
                        0.26f to Color.Transparent,
                        0.56f to Color.Transparent,
                        0.64f to accent.copy(alpha = 0.28f),
                        0.72f to Color.White.copy(alpha = 0.16f),
                        0.82f to Color.Transparent,
                        1.0f to Color.Transparent,
                        center = center,
                    ),
                    radius = r * 0.98f,
                    center = center,
                )
                // Fine vinyl grooves
                val grooveRatios = floatArrayOf(0.92f, 0.85f, 0.78f, 0.71f, 0.64f, 0.58f)
                for (ratio in grooveRatios) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = r * ratio,
                        center = center,
                        style = Stroke(width = 1.2f),
                    )
                }
            }

            // Center artwork label with small spindle hole
            Box(contentAlignment = Alignment.Center) {
                WrappedArtwork(
                    imageUrl = imageUrl,
                    contentDescription = imageDescription,
                    shape = CircleShape,
                    fallbackIconRes = fallbackIconRes,
                    size = labelSize,
                    placeholderContainer = accentContainer,
                    placeholderTint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF131317)),
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentContainer),
                )
            }
        }

        // Dynamic morphing play/pause badge anchored at bottom-right
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .size(48.dp),
            shape = RoundedCornerShape(badgeCorner),
            color = accent,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.surfaceContainerLowest),
            shadowElevation = 4.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(if (isPlaying && !isMuted) R.drawable.pause else R.drawable.play),
                    contentDescription = stringResource(if (isPlaying && !isMuted) R.string.pause else R.string.play),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedProportionRow(
    rank: Int,
    title: String,
    subtitle: String,
    trailing: String,
    fraction: Float,
    imageUrl: String?,
    imageDescription: String,
    artworkShape: Shape,
    @DrawableRes fallbackIconRes: Int,
    shape: Shape,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val barSpec: FiniteAnimationSpec<Float> = if (reducedMotion) {
        snap()
    } else {
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)
    }
    val animatedFraction by animateFloatAsState(
        targetValue = if (isVisible) fraction.coerceIn(0.08f, 1f) else 0f,
        animationSpec = barSpec,
        label = "wrappedBar",
    )
    val rankShape = when (rank % 3) {
        0 -> MaterialShapes.Cookie4Sided.toShape()
        1 -> MaterialShapes.Cookie6Sided.toShape()
        else -> MaterialShapes.Sunny.toShape()
    }
    val rankBg = when (rank % 3) {
        0 -> MaterialTheme.colorScheme.secondaryContainer
        1 -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val rankFg = when (rank % 3) {
        0 -> MaterialTheme.colorScheme.onSecondaryContainer
        1 -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val rankTilt = if (rank % 2 == 0) -7f else 7f
    val strokePx = with(LocalDensity.current) { 5.dp.toPx() }
    val barStroke = remember(strokePx) { Stroke(width = strokePx, cap = StrokeCap.Round) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .graphicsLayer { rotationZ = rankTilt }
                    .clip(rankShape)
                    .background(rankBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "$rank",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = rankFg,
                        fontFeatureSettings = "tnum",
                    ),
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.width(10.dp))
            WrappedArtwork(
                imageUrl = imageUrl,
                contentDescription = imageDescription,
                shape = artworkShape,
                fallbackIconRes = fallbackIconRes,
                size = 46.dp,
                placeholderContainer = MaterialTheme.colorScheme.surfaceContainerHighest,
                placeholderTint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (trailing.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = rankBg.copy(alpha = 0.85f),
                            contentColor = rankFg,
                        ) {
                            Text(
                                text = trailing,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LinearWavyProgressIndicator(
                    progress = { animatedFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    stroke = barStroke,
                    trackStroke = barStroke,
                    amplitude = { p -> if (p > 0f && rank == 2 && !reducedMotion) 0.7f else 0f },
                    wavelength = WavyProgressIndicatorDefaults.LinearDeterminateWavelength * 0.75f,
                    stopSize = 0.dp,
                )
            }
        }
    }
}
