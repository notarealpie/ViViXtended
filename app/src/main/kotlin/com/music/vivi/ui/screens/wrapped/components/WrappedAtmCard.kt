/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.components

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.music.vivi.R
import com.music.vivi.ui.component.formatExpressiveDuration
import com.music.vivi.ui.screens.wrapped.WrappedConstants
import com.music.vivi.ui.screens.wrapped.WrappedState
import com.music.vivi.ui.theme.LocalPureBlack
import com.music.vivi.ui.utils.resize
import java.text.NumberFormat

enum class WrappedShareCardStyle {
    Poster,
    Vinyl,
}

@Composable
fun WrappedAtmCard(
    state: WrappedState,
    style: WrappedShareCardStyle = WrappedShareCardStyle.Poster,
    modifier: Modifier = Modifier,
) {
    when (style) {
        WrappedShareCardStyle.Poster -> WrappedPosterShareCard(state = state, modifier = modifier)
        WrappedShareCardStyle.Vinyl -> WrappedVinylShareCard(state = state, modifier = modifier)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WrappedPosterShareCard(
    state: WrappedState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val isPureBlack = LocalPureBlack.current
    val year = WrappedConstants.YEAR

    val cookie9Shape = MaterialShapes.Cookie9Sided.toShape()
    val cookie6Shape = MaterialShapes.Cookie6Sided.toShape()
    val sunnyShape = MaterialShapes.Sunny.toShape()
    val softBurstShape = MaterialShapes.SoftBurst.toShape()
    val clover8Shape = MaterialShapes.Clover8Leaf.toShape()
    val archShape = MaterialShapes.Arch.toShape()

    val noData = stringResource(R.string.wrapped_no_data)
    val formatter = remember { NumberFormat.getIntegerInstance() }
    val durationText = remember(state.totalPlayTimeMs, state.totalMinutes) {
        formatExpressiveDuration(state.totalPlayTimeMs.coerceAtLeast(state.totalMinutes * 60_000L))
    }

    val topSong = state.topSong
    val topAlbum = state.topAlbum
    val topArtist = state.topArtist
    val topSongTitle = topSong?.title ?: noData
    val topSongArtist = topSong?.artistName.orEmpty()
    val topSongTime = remember(topSong?.timeListened) {
        topSong?.timeListened?.takeIf { it > 0L }?.let(::formatExpressiveDuration)
    }
    val topSongPlays = topSong?.songCountListened ?: 0
    val topAlbumTitle = topAlbum?.title ?: noData
    val topArtistName = topArtist?.artist?.name ?: noData

    val bgTop = if (isPureBlack) Color(0xFF0A0A0D) else lerp(scheme.primaryContainer, scheme.primary, 0.36f)
    val bgMid = if (isPureBlack) lerp(Color.Black, scheme.primary, 0.16f) else lerp(scheme.surfaceContainerLowest, scheme.secondaryContainer, 0.65f)
    val bgBottom = if (isPureBlack) Color.Black else lerp(scheme.tertiaryContainer, scheme.tertiary, 0.34f)
    val heroTextColor = if (isPureBlack) scheme.primary else scheme.onPrimaryContainer

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .wrapContentHeight(),
        shape = RoundedCornerShape(34.dp),
        border = BorderStroke(1.5.dp, scheme.primary.copy(alpha = 0.34f)),
        color = bgMid,
        shadowElevation = 8.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(bgTop, bgMid, bgBottom))),
        ) {
            // Static expressive shape accents — zero infinite loops so software export stays crisp.
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 52.dp, y = (-44).dp)
                    .size(196.dp)
                    .graphicsLayer { rotationZ = 14f }
                    .clip(softBurstShape)
                    .background(scheme.primary.copy(alpha = if (isPureBlack) 0.20f else 0.28f)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = (-48).dp, y = 44.dp)
                    .size(172.dp)
                    .graphicsLayer { rotationZ = -12f }
                    .clip(clover8Shape)
                    .background(scheme.tertiary.copy(alpha = if (isPureBlack) 0.18f else 0.28f)),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShareCardHeader(year = year, logoShape = cookie9Shape)

                // Editorial listening-time hero banner
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = if (isPureBlack) scheme.surfaceContainerHigh else scheme.primary,
                    contentColor = if (isPureBlack) scheme.onSurface else scheme.onPrimary,
                    shadowElevation = 4.dp,
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .offset(x = 28.dp, y = 4.dp)
                                .size(124.dp)
                                .graphicsLayer { rotationZ = 18f }
                                .clip(sunnyShape)
                                .background(
                                    (if (isPureBlack) scheme.primary else scheme.onPrimary).copy(alpha = 0.16f),
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer { rotationZ = -8f }
                                        .clip(cookie6Shape)
                                        .background(
                                            (if (isPureBlack) scheme.primary else scheme.onPrimary).copy(alpha = 0.20f),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.headphones),
                                        contentDescription = null,
                                        tint = if (isPureBlack) scheme.primary else scheme.onPrimary,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.total_listening_time),
                                    style = typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = (if (isPureBlack) scheme.onSurface else scheme.onPrimary).copy(alpha = 0.88f),
                                )
                            }
                            Text(
                                text = durationText,
                                style = typography.displaySmall.copy(
                                    fontSize = 40.sp,
                                    lineHeight = 44.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-1.4).sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (isPureBlack) heroTextColor else scheme.onPrimary,
                                maxLines = 1,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ShareMetricChip(
                                    value = formatter.format(state.uniqueSongCount),
                                    label = stringResource(R.string.songs),
                                    bg = (if (isPureBlack) scheme.primary else scheme.onPrimary).copy(alpha = 0.18f),
                                    fg = if (isPureBlack) scheme.onSurface else scheme.onPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                ShareMetricChip(
                                    value = formatter.format(state.uniqueArtistCount),
                                    label = stringResource(R.string.artists),
                                    bg = (if (isPureBlack) scheme.primary else scheme.onPrimary).copy(alpha = 0.18f),
                                    fg = if (isPureBlack) scheme.onSurface else scheme.onPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                ShareMetricChip(
                                    value = formatter.format(state.uniqueAlbumCount),
                                    label = stringResource(R.string.albums),
                                    bg = (if (isPureBlack) scheme.primary else scheme.onPrimary).copy(alpha = 0.18f),
                                    fg = if (isPureBlack) scheme.onSurface else scheme.onPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Hero #1 song spotlight
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = scheme.surfaceContainerLowest.copy(alpha = if (isPureBlack) 0.92f else 0.95f),
                    contentColor = scheme.onSurface,
                    border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.20f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            SoftwareArtwork(
                                context = context,
                                imageUrl = topSong?.thumbnailUrl?.resize(256, 256),
                                contentDescription = stringResource(R.string.wrapped_top_song_album_art_content_description),
                                shape = RoundedCornerShape(18.dp),
                                fallbackIconRes = R.drawable.music_note,
                                size = 82.dp,
                                placeholderBg = scheme.primaryContainer,
                                placeholderTint = scheme.onPrimaryContainer,
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = 7.dp, y = (-7).dp)
                                    .size(32.dp)
                                    .graphicsLayer { rotationZ = 10f }
                                    .clip(sunnyShape)
                                    .background(scheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "#1",
                                    style = typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = scheme.onPrimary,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Surface(
                                modifier = Modifier.graphicsLayer { rotationZ = -2f },
                                shape = CircleShape,
                                color = scheme.primaryContainer,
                                contentColor = scheme.onPrimaryContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.wrapped_card_top_song),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                )
                            }
                            Text(
                                text = topSongTitle,
                                style = typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.2).sp,
                                ),
                                color = scheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (topSongArtist.isNotBlank()) {
                                Text(
                                    text = topSongArtist,
                                    style = typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!topSongTime.isNullOrBlank() || topSongPlays > 0) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (!topSongTime.isNullOrBlank()) {
                                        Text(
                                            text = topSongTime,
                                            style = typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = scheme.secondary,
                                        )
                                    }
                                    if (topSongPlays > 0) {
                                        Text(
                                            text = stringResource(R.string.wrapped_plays_count, topSongPlays),
                                            style = typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = scheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Side-by-side Top Artist & Top Album editorial tiles with subtle opposing tilts
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PosterMiniFeatureTile(
                        label = stringResource(R.string.wrapped_card_top_artist),
                        title = topArtistName,
                        imageUrl = topArtist?.artist?.thumbnailUrl?.resize(256, 256),
                        imageDescription = stringResource(R.string.wrapped_artist_image_content_description),
                        artworkShape = clover8Shape,
                        fallbackIconRes = R.drawable.person,
                        containerColor = scheme.secondaryContainer.copy(alpha = 0.96f),
                        contentColor = scheme.onSecondaryContainer,
                        context = context,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer { rotationZ = -1.2f },
                    )
                    PosterMiniFeatureTile(
                        label = stringResource(R.string.wrapped_card_top_album),
                        title = topAlbumTitle,
                        imageUrl = topAlbum?.thumbnailUrl?.resize(256, 256),
                        imageDescription = stringResource(R.string.album_art_for, topAlbumTitle),
                        artworkShape = archShape,
                        fallbackIconRes = R.drawable.album,
                        containerColor = scheme.tertiaryContainer.copy(alpha = 0.96f),
                        contentColor = scheme.onTertiaryContainer,
                        context = context,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer { rotationZ = 1.2f },
                    )
                }

                ShareCardFooter(year = year, stampShape = cookie6Shape)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WrappedVinylShareCard(
    state: WrappedState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val isPureBlack = LocalPureBlack.current
    val year = WrappedConstants.YEAR

    val cookie9Shape = MaterialShapes.Cookie9Sided.toShape()
    val cookie6Shape = MaterialShapes.Cookie6Sided.toShape()
    val clover8Shape = MaterialShapes.Clover8Leaf.toShape()
    val archShape = MaterialShapes.Arch.toShape()
    val sunnyShape = MaterialShapes.Sunny.toShape()

    val noData = stringResource(R.string.wrapped_no_data)
    val formatter = remember { NumberFormat.getIntegerInstance() }
    val durationText = remember(state.totalPlayTimeMs, state.totalMinutes) {
        formatExpressiveDuration(state.totalPlayTimeMs.coerceAtLeast(state.totalMinutes * 60_000L))
    }

    val topSong = state.topSong
    val topArtist = state.topArtist
    val topAlbum = state.topAlbum
    val topSongTitle = topSong?.title ?: noData
    val topSongArtist = topSong?.artistName.orEmpty()
    val topSongTime = remember(topSong?.timeListened) {
        topSong?.timeListened?.takeIf { it > 0L }?.let(::formatExpressiveDuration)
    }
    val topSongPlays = topSong?.songCountListened ?: 0
    val topArtistName = topArtist?.artist?.name ?: noData
    val topAlbumTitle = topAlbum?.title ?: noData

    val bgStart = if (isPureBlack) Color(0xFF0A0A0D) else lerp(scheme.tertiaryContainer, scheme.primary, 0.32f)
    val bgMid = if (isPureBlack) lerp(Color.Black, scheme.tertiary, 0.14f) else lerp(scheme.surfaceContainerLowest, scheme.secondaryContainer, 0.50f)
    val bgEnd = if (isPureBlack) Color.Black else lerp(scheme.primaryContainer, scheme.primary, 0.24f)
    val vinylAccent = scheme.primary

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .wrapContentHeight(),
        shape = RoundedCornerShape(34.dp),
        border = BorderStroke(1.5.dp, scheme.primary.copy(alpha = 0.34f)),
        color = bgEnd,
        shadowElevation = 8.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(bgStart, bgMid, bgEnd))),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 42.dp, y = 42.dp)
                    .size(164.dp)
                    .graphicsLayer { rotationZ = 15f }
                    .clip(sunnyShape)
                    .background(scheme.tertiary.copy(alpha = if (isPureBlack) 0.18f else 0.24f)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-42).dp, y = 78.dp)
                    .size(124.dp)
                    .graphicsLayer { rotationZ = -18f }
                    .clip(clover8Shape)
                    .background(scheme.secondary.copy(alpha = if (isPureBlack) 0.14f else 0.22f)),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ShareCardHeader(year = year, logoShape = cookie9Shape)

                // Collector's record sleeve + peeking grooved vinyl disc
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(166.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // Static vinyl disc tucked behind the sleeve on the right
                    Box(
                        modifier = Modifier
                            .offset(x = 56.dp)
                            .size(156.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension * 0.5f
                            val center = Offset(size.width * 0.5f, size.height * 0.5f)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF2E2E35), Color(0xFF141418), Color(0xFF0A0A0D)),
                                    center = center,
                                    radius = r,
                                ),
                                radius = r,
                                center = center,
                            )
                            drawCircle(
                                brush = Brush.sweepGradient(
                                    0.0f to Color.Transparent,
                                    0.12f to vinylAccent.copy(alpha = 0.36f),
                                    0.20f to Color.White.copy(alpha = 0.22f),
                                    0.32f to Color.Transparent,
                                    0.62f to Color.Transparent,
                                    0.72f to scheme.tertiary.copy(alpha = 0.28f),
                                    0.80f to Color.White.copy(alpha = 0.18f),
                                    0.90f to Color.Transparent,
                                    1.0f to Color.Transparent,
                                    center = center,
                                ),
                                radius = r * 0.98f,
                                center = center,
                            )
                            val grooves = floatArrayOf(0.92f, 0.85f, 0.78f, 0.71f, 0.64f, 0.57f)
                            for (ratio in grooves) {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.09f),
                                    radius = r * ratio,
                                    center = center,
                                    style = Stroke(width = 1.2f),
                                )
                            }
                        }
                        SoftwareArtwork(
                            context = context,
                            imageUrl = topSong?.thumbnailUrl?.resize(256, 256),
                            contentDescription = stringResource(R.string.wrapped_top_song_album_art_content_description),
                            shape = CircleShape,
                            fallbackIconRes = R.drawable.music_note,
                            size = 64.dp,
                            placeholderBg = scheme.primaryContainer,
                            placeholderTint = scheme.onPrimaryContainer,
                        )
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF141418)),
                        )
                    }

                    // Foreground album sleeve square with playful record tilt & #1 hype sticker
                    Box(
                        modifier = Modifier
                            .offset(x = (-50).dp)
                            .graphicsLayer { rotationZ = -2.5f },
                    ) {
                        Surface(
                            modifier = Modifier.size(154.dp),
                            shape = RoundedCornerShape(22.dp),
                            shadowElevation = 10.dp,
                            color = scheme.surfaceContainerHigh,
                        ) {
                            SoftwareArtwork(
                                context = context,
                                imageUrl = topSong?.thumbnailUrl?.resize(512, 512),
                                contentDescription = stringResource(R.string.wrapped_top_song_album_art_content_description),
                                shape = RoundedCornerShape(22.dp),
                                fallbackIconRes = R.drawable.music_note,
                                size = 154.dp,
                                placeholderBg = scheme.primaryContainer,
                                placeholderTint = scheme.onPrimaryContainer,
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset(x = (-10).dp, y = (-8).dp)
                                .size(40.dp)
                                .graphicsLayer { rotationZ = -10f },
                            shape = sunnyShape,
                            color = scheme.primary,
                            contentColor = scheme.onPrimary,
                            border = BorderStroke(2.dp, scheme.surfaceContainerLowest),
                            shadowElevation = 4.dp,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "#1",
                                    style = typography.labelMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                        }
                    }
                }

                // Focused #1 Top Song plaque (contains only Top Song metadata, never total listening time)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = scheme.surfaceContainerLowest.copy(alpha = if (isPureBlack) 0.92f else 0.95f),
                    contentColor = scheme.onSurface,
                    border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.20f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Surface(
                                modifier = Modifier.graphicsLayer { rotationZ = -2f },
                                shape = CircleShape,
                                color = scheme.secondaryContainer,
                                contentColor = scheme.onSecondaryContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.wrapped_card_top_song),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                )
                            }
                            Text(
                                text = topSongTitle,
                                style = typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.2).sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (topSongArtist.isNotBlank()) {
                                Text(
                                    text = topSongArtist,
                                    style = typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (!topSongTime.isNullOrBlank() || topSongPlays > 0) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                if (!topSongTime.isNullOrBlank()) {
                                    Surface(
                                        modifier = Modifier.graphicsLayer { rotationZ = 2f },
                                        shape = CircleShape,
                                        color = scheme.primaryContainer,
                                        contentColor = scheme.onPrimaryContainer,
                                    ) {
                                        Text(
                                            text = topSongTime,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                            style = typography.labelSmall.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            maxLines = 1,
                                        )
                                    }
                                }
                                if (topSongPlays > 0) {
                                    Text(
                                        text = stringResource(R.string.wrapped_plays_count, topSongPlays),
                                        style = typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // Clearly separated Total Listening Time hero card for the whole year
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = if (isPureBlack) scheme.surfaceContainerHigh else scheme.primary,
                    contentColor = if (isPureBlack) scheme.onSurface else scheme.onPrimary,
                    shadowElevation = 4.dp,
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 24.dp, y = (-20).dp)
                                .size(96.dp)
                                .graphicsLayer { rotationZ = 20f }
                                .clip(sunnyShape)
                                .background(
                                    (if (isPureBlack) scheme.primary else scheme.onPrimary).copy(alpha = 0.16f),
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .graphicsLayer { rotationZ = -8f }
                                            .clip(cookie6Shape)
                                            .background(
                                                (if (isPureBlack) scheme.primary else scheme.onPrimary).copy(alpha = 0.20f),
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.headphones),
                                            contentDescription = null,
                                            tint = if (isPureBlack) scheme.primary else scheme.onPrimary,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.total_listening_time),
                                        style = typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                        color = (if (isPureBlack) scheme.onSurface else scheme.onPrimary).copy(alpha = 0.90f),
                                    )
                                }
                                Text(
                                    text = durationText,
                                    style = typography.headlineSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = (-0.8).sp,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = if (isPureBlack) scheme.primary else scheme.onPrimary,
                                    maxLines = 1,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ShareMetricChip(
                                    value = formatter.format(state.uniqueSongCount),
                                    label = stringResource(R.string.songs),
                                    bg = (if (isPureBlack) scheme.primary else scheme.onPrimary).copy(alpha = 0.18f),
                                    fg = if (isPureBlack) scheme.onSurface else scheme.onPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                ShareMetricChip(
                                    value = formatter.format(state.uniqueArtistCount),
                                    label = stringResource(R.string.artists),
                                    bg = (if (isPureBlack) scheme.primary else scheme.onPrimary).copy(alpha = 0.18f),
                                    fg = if (isPureBlack) scheme.onSurface else scheme.onPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                ShareMetricChip(
                                    value = formatter.format(state.uniqueAlbumCount),
                                    label = stringResource(R.string.albums),
                                    bg = (if (isPureBlack) scheme.primary else scheme.onPrimary).copy(alpha = 0.18f),
                                    fg = if (isPureBlack) scheme.onSurface else scheme.onPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Side-by-side Top Artist & Top Album callouts in vibrant tonal containers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VinylCompactCallout(
                        label = stringResource(R.string.wrapped_card_top_artist),
                        value = topArtistName,
                        imageUrl = topArtist?.artist?.thumbnailUrl?.resize(160, 160),
                        imageDescription = stringResource(R.string.wrapped_artist_image_content_description),
                        shape = clover8Shape,
                        fallbackIconRes = R.drawable.person,
                        containerColor = scheme.secondaryContainer.copy(alpha = 0.96f),
                        contentColor = scheme.onSecondaryContainer,
                        context = context,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer { rotationZ = -1f },
                    )
                    VinylCompactCallout(
                        label = stringResource(R.string.wrapped_card_top_album),
                        value = topAlbumTitle,
                        imageUrl = topAlbum?.thumbnailUrl?.resize(160, 160),
                        imageDescription = stringResource(R.string.album_art_for, topAlbumTitle),
                        shape = archShape,
                        fallbackIconRes = R.drawable.album,
                        containerColor = scheme.tertiaryContainer.copy(alpha = 0.96f),
                        contentColor = scheme.onTertiaryContainer,
                        context = context,
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer { rotationZ = 1f },
                    )
                }

                ShareCardFooter(year = year, stampShape = cookie6Shape)
            }
        }
    }
}

@Composable
private fun ShareCardHeader(
    year: Int,
    logoShape: Shape,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.icon),
                contentDescription = stringResource(R.string.wrapped_logo_content_description),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(logoShape),
            )
            Column {
                Text(
                    text = stringResource(R.string.wrapped_intro_title),
                    style = typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = scheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.wrapped_playlist_title, year.toString()),
                    style = typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Surface(
            modifier = Modifier.graphicsLayer { rotationZ = 5f },
            shape = CircleShape,
            color = scheme.primary,
            contentColor = scheme.onPrimary,
            border = BorderStroke(1.5.dp, scheme.surfaceContainerLowest.copy(alpha = 0.85f)),
            shadowElevation = 3.dp,
        ) {
            Text(
                text = "$year",
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                style = typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
    }
}

@Composable
private fun ShareCardFooter(
    year: Int,
    stampShape: Shape,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val qrCodeRes = remember(year) {
        when (year % 3) {
            0 -> R.drawable.qrcode_link1
            1 -> R.drawable.qrcode_link2
            else -> R.drawable.qrcode_link3
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceContainerLowest.copy(alpha = 0.88f),
        contentColor = scheme.onSurface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(10.dp),
                color = Color.White,
            ) {
                Image(
                    painter = painterResource(id = qrCodeRes),
                    contentDescription = stringResource(R.string.wrapped_logo_content_description),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "${stringResource(R.string.wrapped_intro_title)} \u2022 $year",
                    style = typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.wrapped_end_thanks),
                    style = typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .graphicsLayer { rotationZ = -8f }
                    .clip(stampShape)
                    .background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.music_note),
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun ShareMetricChip(
    value: String,
    label: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
) {
    val typography = MaterialTheme.typography
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bg,
        contentColor = fg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                ),
                maxLines = 1,
            )
            Text(
                text = label,
                style = typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                color = fg.copy(alpha = 0.80f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PosterMiniFeatureTile(
    label: String,
    title: String,
    imageUrl: String?,
    imageDescription: String,
    artworkShape: Shape,
    @DrawableRes fallbackIconRes: Int,
    containerColor: Color,
    contentColor: Color,
    context: Context,
    modifier: Modifier = Modifier,
) {
    val typography = MaterialTheme.typography
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SoftwareArtwork(
                    context = context,
                    imageUrl = imageUrl,
                    contentDescription = imageDescription,
                    shape = artworkShape,
                    fallbackIconRes = fallbackIconRes,
                    size = 42.dp,
                    placeholderBg = contentColor.copy(alpha = 0.12f),
                    placeholderTint = contentColor.copy(alpha = 0.7f),
                )
                Text(
                    text = label,
                    style = typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = contentColor.copy(alpha = 0.82f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = title,
                style = typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun VinylCompactCallout(
    label: String,
    value: String,
    imageUrl: String?,
    imageDescription: String,
    shape: Shape,
    @DrawableRes fallbackIconRes: Int,
    containerColor: Color,
    contentColor: Color,
    context: Context,
    modifier: Modifier = Modifier,
) {
    val typography = MaterialTheme.typography

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SoftwareArtwork(
                context = context,
                imageUrl = imageUrl,
                contentDescription = imageDescription,
                shape = shape,
                fallbackIconRes = fallbackIconRes,
                size = 34.dp,
                placeholderBg = contentColor.copy(alpha = 0.14f),
                placeholderTint = contentColor.copy(alpha = 0.78f),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = contentColor.copy(alpha = 0.80f),
                    maxLines = 1,
                )
                Text(
                    text = value,
                    style = typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SoftwareArtwork(
    context: Context,
    imageUrl: String?,
    contentDescription: String,
    shape: Shape,
    @DrawableRes fallbackIconRes: Int,
    size: Dp,
    placeholderBg: Color,
    placeholderTint: Color,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(placeholderBg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(fallbackIconRes),
            contentDescription = null,
            tint = placeholderTint,
            modifier = Modifier.size(size * 0.44f),
        )
        if (!imageUrl.isNullOrBlank()) {
            val request = remember(context, imageUrl) {
                ImageRequest.Builder(context)
                    .data(imageUrl)
                    .allowHardware(false)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
