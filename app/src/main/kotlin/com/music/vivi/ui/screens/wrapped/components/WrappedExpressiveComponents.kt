/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.music.vivi.ui.component.rememberArtworkColorScheme
import com.music.vivi.ui.screens.wrapped.WrappedPage
import com.music.vivi.ui.screens.wrapped.WrappedState
import com.music.vivi.ui.theme.LocalActiveThemeColor
import com.music.vivi.ui.theme.LocalPureBlack
import com.music.vivi.ui.theme.pureBlack
import com.music.vivi.ui.utils.rememberReducedMotion

object WrappedSpacing {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 16.dp
    val Lg = 24.dp
    val Xl = 32.dp
    val Xxl = 48.dp
}

private val TimeSeed = Color(0xFFE11D48)
private val SongSeed = Color(0xFF16A34A)
private val ArtistSeed = Color(0xFFEA580C)
private val AlbumSeed = Color(0xFF2563EB)
private val PlaylistSeed = Color(0xFF0891B2)

@Composable
private fun rememberSeedColorScheme(seed: Color, isPureBlack: Boolean): ColorScheme {
    val style = if (seed.toArgb() == 0xFF000000.toInt()) {
        PaletteStyle.Monochrome
    } else {
        PaletteStyle.Expressive
    }
    val base = rememberDynamicColorScheme(
        seedColor = seed,
        isDark = true,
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

fun WrappedPage.chapterLabel(): String = when (this) {
    WrappedPage.Intro -> "Wrapped"
    WrappedPage.Time -> "Sound"
    WrappedPage.TopSong -> "Top Song"
    WrappedPage.TopSongs -> "Top Songs"
    WrappedPage.TopArtist -> "Top Artist"
    WrappedPage.TopArtists -> "Top Artists"
    WrappedPage.TopAlbums -> "Top Albums"
    WrappedPage.Playlist -> "Playlist"
    WrappedPage.Recap -> "Recap"
}

fun wrappedGroupShape(index: Int, count: Int): Shape {
    val outer = 24.dp
    val inner = 6.dp
    return when {
        count <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@Composable
fun WrappedPageShell(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Center,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    topPadding: Dp = 88.dp,
    bottomPadding: Dp = 96.dp,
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

@Composable
fun WrappedChapterPill(
    label: String,
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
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
    val barSpec: FiniteAnimationSpec<Float> = if (reducedMotion) snap() else tween(durationMillis = 520)
    val animatedFraction by animateFloatAsState(
        targetValue = if (isVisible) fraction.coerceIn(0.08f, 1f) else 0f,
        animationSpec = barSpec,
        label = "wrappedBar",
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "$rank",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    fontFeatureSettings = "tnum",
                ),
                modifier = Modifier.width(26.dp),
                textAlign = TextAlign.Center,
            )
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
                verticalArrangement = Arrangement.spacedBy(3.dp),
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
                        Text(
                            text = trailing,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                        )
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedFraction)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }
    }
}
