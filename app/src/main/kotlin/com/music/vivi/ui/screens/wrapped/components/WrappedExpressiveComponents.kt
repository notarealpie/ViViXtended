/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.music.vivi.R
import com.music.vivi.ui.screens.wrapped.WrappedScreenType
import com.music.vivi.ui.theme.LocalActiveThemeColor
import com.music.vivi.ui.theme.LocalPureBlack
import com.music.vivi.ui.theme.pureBlack
import com.music.vivi.ui.utils.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.roundToLong

object WrappedSpacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 16.dp
    val Lg = 24.dp
    val Xl = 32.dp
    val Xxl = 48.dp
}

// Cohesive, non-bouncy M3E motion language shared across every Wrapped slide.
private val WrappedCountEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

internal fun wrappedSpatialSpec(reducedMotion: Boolean): FiniteAnimationSpec<IntOffset> =
    if (reducedMotion) snap()
    else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

internal fun wrappedScaleSpec(reducedMotion: Boolean): FiniteAnimationSpec<Float> =
    if (reducedMotion) snap()
    else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

internal fun wrappedEffectsSpec(reducedMotion: Boolean, durationMillis: Int = 260): FiniteAnimationSpec<Float> =
    if (reducedMotion) snap()
    else tween(durationMillis = durationMillis, easing = FastOutSlowInEasing)

private val WrappedMinutesSeed = Color(0xFFE11D48)
private val WrappedSongsSeed = Color(0xFF22C55E)
private val WrappedAlbumsSeed = Color(0xFF2563EB)
private val WrappedArtistsSeed = Color(0xFFF97316)
private val WrappedPlaylistSeed = Color(0xFF06B6D4)

private fun seedForScreen(screen: WrappedScreenType, activeThemeColor: Color): Color = when (screen) {
    WrappedScreenType.Welcome,
    WrappedScreenType.Conclusion -> activeThemeColor
    WrappedScreenType.MinutesTease,
    WrappedScreenType.MinutesReveal -> WrappedMinutesSeed
    WrappedScreenType.TotalSongs,
    WrappedScreenType.TopSongReveal,
    WrappedScreenType.Top5Songs -> WrappedSongsSeed
    WrappedScreenType.TotalAlbums,
    WrappedScreenType.TopAlbumReveal,
    WrappedScreenType.Top5Albums -> WrappedAlbumsSeed
    WrappedScreenType.TotalArtists,
    WrappedScreenType.TopArtistReveal,
    WrappedScreenType.Top5Artists -> WrappedArtistsSeed
    WrappedScreenType.Playlist -> WrappedPlaylistSeed
}

@Composable
fun rememberWrappedChapterColorSchemes(
    screens: List<WrappedScreenType>
): Map<WrappedScreenType, ColorScheme> {
    val activeThemeColor = LocalActiveThemeColor.current
    val isPureBlack = LocalPureBlack.current

    val welcomeScheme = rememberSeedScheme(activeThemeColor, isPureBlack)
    val minutesScheme = rememberSeedScheme(WrappedMinutesSeed, isPureBlack)
    val songsScheme = rememberSeedScheme(WrappedSongsSeed, isPureBlack)
    val albumsScheme = rememberSeedScheme(WrappedAlbumsSeed, isPureBlack)
    val artistsScheme = rememberSeedScheme(WrappedArtistsSeed, isPureBlack)
    val playlistScheme = rememberSeedScheme(WrappedPlaylistSeed, isPureBlack)

    return remember(screens, welcomeScheme, minutesScheme, songsScheme, albumsScheme, artistsScheme, playlistScheme) {
        screens.associateWith { screen ->
            when (screen) {
                WrappedScreenType.Welcome,
                WrappedScreenType.Conclusion -> welcomeScheme
                WrappedScreenType.MinutesTease,
                WrappedScreenType.MinutesReveal -> minutesScheme
                WrappedScreenType.TotalSongs,
                WrappedScreenType.TopSongReveal,
                WrappedScreenType.Top5Songs -> songsScheme
                WrappedScreenType.TotalAlbums,
                WrappedScreenType.TopAlbumReveal,
                WrappedScreenType.Top5Albums -> albumsScheme
                WrappedScreenType.TotalArtists,
                WrappedScreenType.TopArtistReveal,
                WrappedScreenType.Top5Artists -> artistsScheme
                WrappedScreenType.Playlist -> playlistScheme
            }
        }
    }
}

@Composable
private fun rememberSeedScheme(seed: Color, isPureBlack: Boolean): ColorScheme {
    val style = if (seed.toArgb() == 0xFF000000.toInt()) {
        PaletteStyle.Monochrome
    } else {
        PaletteStyle.Expressive
    }
    val baseScheme = rememberDynamicColorScheme(
        seedColor = seed,
        isDark = true,
        specVersion = ColorSpec.SpecVersion.SPEC_2025,
        style = style
    )
    return remember(baseScheme, isPureBlack) {
        baseScheme.pureBlack(isPureBlack)
    }
}

@Composable
fun rememberWrappedChapterColorScheme(screen: WrappedScreenType): ColorScheme {
    val activeThemeColor = LocalActiveThemeColor.current
    val isPureBlack = LocalPureBlack.current
    return rememberSeedScheme(seedForScreen(screen, activeThemeColor), isPureBlack)
}

@Composable
fun WrappedPageContainer(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Center,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = WrappedSpacing.Lg, vertical = WrappedSpacing.Xl),
            horizontalAlignment = horizontalAlignment,
            verticalArrangement = verticalArrangement,
            content = content
        )
    }
}

fun wrappedGroupItemShape(index: Int, count: Int): Shape {
    val outer = 24.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedStatCounterPage(
    value: Long,
    isVisible: Boolean,
    badgeShape: Shape,
    badgeIconRes: Int,
    titleContent: @Composable () -> Unit,
    subtitleContent: @Composable () -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val animatedValue = remember { Animatable(0f) }
    val textMeasurer = rememberTextMeasurer()
    var revealStage by remember { mutableIntStateOf(0) }

    val countSpec = if (reducedMotion) snap<Float>() else tween(durationMillis = 720, easing = WrappedCountEasing)
    val enterSpatial = wrappedSpatialSpec(reducedMotion)
    val enterScale = wrappedScaleSpec(reducedMotion)
    val enterEffects = wrappedEffectsSpec(reducedMotion)

    LaunchedEffect(isVisible, value, reducedMotion) {
        if (!isVisible) return@LaunchedEffect
        if (reducedMotion || value <= 0L) {
            revealStage = 3
            animatedValue.snapTo(value.toFloat())
            return@LaunchedEffect
        }
        if (revealStage < 3) {
            revealStage = 1
            delay(50)
            revealStage = 2
            delay(65)
            revealStage = 3
        }
        animatedValue.animateTo(
            targetValue = value.toFloat(),
            animationSpec = countSpec
        )
    }

    WrappedPageContainer {
        AnimatedVisibility(
            visible = revealStage >= 1,
            enter = fadeIn(enterEffects) + scaleIn(initialScale = 0.90f, animationSpec = enterScale)
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(badgeShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(badgeIconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        Spacer(Modifier.height(WrappedSpacing.Lg))

        AnimatedVisibility(
            visible = revealStage >= 1,
            enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 12 }
        ) {
            titleContent()
        }

        Spacer(Modifier.height(WrappedSpacing.Sm))

        AnimatedVisibility(
            visible = revealStage >= 2,
            enter = fadeIn(enterEffects) + scaleIn(initialScale = 0.94f, animationSpec = enterScale)
        ) {
            val baseStyle = MaterialTheme.typography.displayLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                fontFeatureSettings = "tnum"
            )
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val maxWidthPx = constraints.maxWidth
                val textStyle = remember(value, maxWidthPx, baseStyle) {
                    val finalText = value.toString()
                    var style = baseStyle.copy(fontSize = 80.sp, letterSpacing = (-2.5).sp)
                    var measuredWidth = textMeasurer.measure(finalText, style).size.width
                    while (measuredWidth > maxWidthPx && style.fontSize > 38.sp) {
                        style = style.copy(fontSize = style.fontSize * 0.92f)
                        measuredWidth = textMeasurer.measure(finalText, style).size.width
                    }
                    style.copy(lineHeight = style.fontSize * 1.04f)
                }
                val displayValue = animatedValue.value.roundToLong().coerceIn(0L, value.coerceAtLeast(0L))
                Text(
                    text = displayValue.toString(),
                    style = textStyle,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.height(WrappedSpacing.Lg))

        AnimatedVisibility(
            visible = revealStage >= 3,
            enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 16 }
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = WrappedSpacing.Lg, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    subtitleContent()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedSpotlightPage(
    title: String,
    imageUrl: String?,
    imageContentDescription: String,
    artworkShape: Shape,
    sealShape: Shape,
    fallbackIconRes: Int,
    heading: String,
    detail: String,
    isVisible: Boolean
) {
    val reducedMotion = rememberReducedMotion()
    var revealStage by remember { mutableIntStateOf(0) }

    val enterSpatial = wrappedSpatialSpec(reducedMotion)
    val enterScale = wrappedScaleSpec(reducedMotion)
    val enterEffects = wrappedEffectsSpec(reducedMotion)

    LaunchedEffect(isVisible, reducedMotion) {
        if (!isVisible) return@LaunchedEffect
        if (reducedMotion) {
            revealStage = 3
        } else if (revealStage < 3) {
            revealStage = 1
            delay(55)
            revealStage = 2
            delay(70)
            revealStage = 3
        }
    }

    WrappedPageContainer {
        AnimatedVisibility(
            visible = revealStage >= 1,
            enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { -12 }
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            ) {
                Text(
                    text = title,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(WrappedSpacing.Lg))

        AnimatedVisibility(
            visible = revealStage >= 2,
            enter = fadeIn(enterEffects) + scaleIn(initialScale = 0.93f, animationSpec = enterScale)
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                // Expressive subtle halo behind clean artwork so cover text is never clipped.
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .clip(artworkShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(fallbackIconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(64.dp)
                    )
                    if (!imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = imageContentDescription,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .offset(x = 10.dp, y = (-10).dp)
                        .size(56.dp)
                        .clip(sealShape)
                        .background(MaterialTheme.colorScheme.secondary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#1",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSecondary,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(WrappedSpacing.Lg))

        AnimatedVisibility(
            visible = revealStage >= 3,
            enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 18 }
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 24.dp, y = 24.dp)
                            .size(96.dp)
                            .clip(sealShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = WrappedSpacing.Lg, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = heading,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.4).sp,
                                textAlign = TextAlign.Center
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.10f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Text(
                                text = detail,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

data class WrappedTop5Item(
    val key: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val imageContentDescription: String
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedTop5Page(
    title: String,
    items: List<WrappedTop5Item>,
    artworkShape: Shape,
    sealShape: Shape,
    fallbackIconRes: Int,
    isVisible: Boolean
) {
    val reducedMotion = rememberReducedMotion()
    var headerRevealed by remember { mutableIntStateOf(0) }
    var visibleCount by remember { mutableIntStateOf(0) }

    val enterSpatial = wrappedSpatialSpec(reducedMotion)
    val enterEffects = wrappedEffectsSpec(reducedMotion, durationMillis = 240)

    LaunchedEffect(isVisible, items.size, reducedMotion) {
        if (!isVisible) return@LaunchedEffect
        headerRevealed = 1
        if (reducedMotion) {
            visibleCount = items.size
        } else if (visibleCount < items.size) {
            for (i in (visibleCount + 1)..items.size) {
                visibleCount = i
                delay(48)
            }
        }
    }

    WrappedPageContainer {
        AnimatedVisibility(
            visible = headerRevealed >= 1,
            enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { -12 }
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            )
        }

        Spacer(modifier = Modifier.height(WrappedSpacing.Lg))

        if (items.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Text(
                    text = stringResource(R.string.wrapped_no_data),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier.padding(WrappedSpacing.Lg)
                )
            }
            return@WrappedPageContainer
        }

        val firstItem = items.first()
        val remaining = items.drop(1)

        Column(modifier = Modifier.fillMaxWidth()) {
            AnimatedVisibility(
                visible = visibleCount >= 1,
                enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 16 }
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 22.dp, y = 22.dp)
                                .size(86.dp)
                                .clip(sealShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = WrappedSpacing.Md, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(sealShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "#1",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            WrappedThumbnail(
                                imageUrl = firstItem.imageUrl,
                                contentDescription = firstItem.imageContentDescription,
                                shape = artworkShape,
                                fallbackIconRes = fallbackIconRes,
                                size = 60.dp,
                                placeholderContainerColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.10f),
                                placeholderIconTint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = firstItem.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = firstItem.subtitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.80f),
                                        fontFeatureSettings = "tnum"
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (remaining.isNotEmpty()) {
                Spacer(modifier = Modifier.height(WrappedSpacing.Sm))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    remaining.forEachIndexed { idx, item ->
                        key(item.key) {
                            val rank = idx + 2
                            AnimatedVisibility(
                                visible = visibleCount >= rank,
                                enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 12 }
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = wrappedGroupItemShape(idx, remaining.size),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = WrappedSpacing.Md, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$rank",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            modifier = Modifier.width(32.dp),
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        WrappedThumbnail(
                                            imageUrl = item.imageUrl,
                                            contentDescription = item.imageContentDescription,
                                            shape = artworkShape,
                                            fallbackIconRes = fallbackIconRes,
                                            size = 48.dp,
                                            placeholderContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            placeholderIconTint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.subtitle,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedThumbnail(
    imageUrl: String?,
    contentDescription: String,
    shape: Shape,
    fallbackIconRes: Int,
    size: Dp,
    placeholderContainerColor: Color,
    placeholderIconTint: Color
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(placeholderContainerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(fallbackIconRes),
            contentDescription = null,
            tint = placeholderIconTint.copy(alpha = 0.6f),
            modifier = Modifier.size(size * 0.44f)
        )
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}
