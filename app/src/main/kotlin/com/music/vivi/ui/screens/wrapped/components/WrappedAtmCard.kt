/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
import com.music.vivi.ui.component.TotalListeningTimeHeroCard
import com.music.vivi.ui.component.formatExpressiveDuration
import com.music.vivi.ui.screens.wrapped.WrappedConstants
import com.music.vivi.ui.screens.wrapped.WrappedState
import com.music.vivi.ui.utils.resize

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedAtmCard(
    state: WrappedState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    val cookie9Shape = MaterialShapes.Cookie9Sided.toShape()
    val sunnyShape = MaterialShapes.Sunny.toShape()
    val archShape = MaterialShapes.Arch.toShape()
    val clover8Shape = MaterialShapes.Clover8Leaf.toShape()

    val noData = stringResource(R.string.wrapped_no_data)
    val topSong = state.topSongs.firstOrNull()
    val topAlbum = state.topAlbum
    val topArtist = state.topArtists.firstOrNull()

    val topSongTitle = topSong?.title ?: noData
    val topSongArtist = topSong?.artistName.orEmpty()
    val topSongTime = remember(topSong?.timeListened) {
        topSong?.timeListened?.takeIf { it > 0L }?.let(::formatExpressiveDuration)
    }

    val topAlbumTitle = topAlbum?.title ?: noData
    val topAlbumTime = remember(topAlbum?.timeListened) {
        topAlbum?.timeListened?.takeIf { it > 0L }?.let(::formatExpressiveDuration)
    }

    val topArtistName = topArtist?.artist?.name ?: noData
    val topArtistTime = remember(topArtist?.timeListened) {
        topArtist?.timeListened?.takeIf { it > 0L }?.let(::formatExpressiveDuration)
    }

    val qrCodeRes = remember {
        listOf(
            R.drawable.qrcode_link1,
            R.drawable.qrcode_link2,
            R.drawable.qrcode_link3
        ).random()
    }

    val outerShape = RoundedCornerShape(32.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .wrapContentHeight(),
        shape = outerShape,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
        color = colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                            colorScheme.surfaceContainerLowest
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Brand header with M3E emblem + year pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(cookie9Shape)
                            .background(colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.icon),
                            contentDescription = stringResource(R.string.wrapped_logo_content_description),
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text(
                            text = stringResource(R.string.wrapped_intro_title),
                            style = typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.wrapped_playlist_title, WrappedConstants.YEAR),
                            style = typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = colorScheme.primary,
                    contentColor = colorScheme.onPrimary
                ) {
                    Text(
                        text = "${WrappedConstants.YEAR}",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        style = typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }

            // 2. Hero Listening Time card (reused from Stats page, unclipped stacked pills)
            TotalListeningTimeHeroCard(
                totalPlayTimeMs = state.totalPlayTimeMs.takeIf { it > 0L } ?: (state.totalMinutes * 60_000L),
                uniqueSongsCount = state.uniqueSongCount,
                uniqueArtistsCount = state.uniqueArtistCount,
                uniqueAlbumsCount = state.totalAlbums,
            )

            // 3. Connected Expressive Top-3 Card Group (full width so titles never break mid-word)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WrappedPosterHighlightRow(
                    label = stringResource(R.string.wrapped_card_top_song),
                    title = topSongTitle,
                    subtitle = topSongArtist.takeIf { it.isNotBlank() },
                    durationLabel = topSongTime,
                    imageUrl = topSong?.thumbnailUrl?.resize(256, 256),
                    imageContentDescription = stringResource(R.string.wrapped_top_song_album_art_content_description),
                    artworkShape = RoundedCornerShape(16.dp),
                    watermarkShape = sunnyShape,
                    fallbackIconRes = R.drawable.music_note,
                    containerColor = colorScheme.secondaryContainer,
                    contentColor = colorScheme.onSecondaryContainer,
                    accentColor = colorScheme.secondary,
                    onAccentColor = colorScheme.onSecondary,
                    cardShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                    artworkSize = 66.dp,
                    context = context,
                    rankBadge = "#1"
                )

                WrappedPosterHighlightRow(
                    label = stringResource(R.string.wrapped_card_top_album),
                    title = topAlbumTitle,
                    subtitle = null,
                    durationLabel = topAlbumTime,
                    imageUrl = topAlbum?.thumbnailUrl?.resize(256, 256),
                    imageContentDescription = stringResource(R.string.album_art_for, topAlbumTitle),
                    artworkShape = RoundedCornerShape(14.dp),
                    watermarkShape = archShape,
                    fallbackIconRes = R.drawable.album,
                    containerColor = colorScheme.tertiaryContainer,
                    contentColor = colorScheme.onTertiaryContainer,
                    accentColor = colorScheme.tertiary,
                    onAccentColor = colorScheme.onTertiary,
                    cardShape = RoundedCornerShape(8.dp),
                    artworkSize = 60.dp,
                    context = context
                )

                WrappedPosterHighlightRow(
                    label = stringResource(R.string.wrapped_card_top_artist),
                    title = topArtistName,
                    subtitle = null,
                    durationLabel = topArtistTime,
                    imageUrl = topArtist?.artist?.thumbnailUrl?.resize(256, 256),
                    imageContentDescription = stringResource(R.string.wrapped_artist_image_content_description),
                    artworkShape = CircleShape,
                    watermarkShape = clover8Shape,
                    fallbackIconRes = R.drawable.person,
                    containerColor = colorScheme.surfaceContainerHighest,
                    contentColor = colorScheme.onSurface,
                    accentColor = colorScheme.primary,
                    onAccentColor = colorScheme.onPrimary,
                    cardShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                    artworkSize = 60.dp,
                    context = context
                )
            }

            // 4. Anchored tonal footer with scannable QR code
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = colorScheme.surfaceContainerHigh,
                contentColor = colorScheme.onSurface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White
                    ) {
                        Image(
                            painter = painterResource(id = qrCodeRes),
                            contentDescription = stringResource(R.string.wrapped_logo_content_description),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = "${stringResource(R.string.wrapped_intro_title)} \u2022 ${WrappedConstants.YEAR}",
                            style = typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.wrapped_end_thanks),
                            style = typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(cookie9Shape)
                            .background(colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.music_note),
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedPosterHighlightRow(
    label: String,
    title: String,
    subtitle: String?,
    durationLabel: String?,
    imageUrl: String?,
    imageContentDescription: String,
    artworkShape: Shape,
    watermarkShape: Shape,
    fallbackIconRes: Int,
    containerColor: Color,
    contentColor: Color,
    accentColor: Color,
    onAccentColor: Color,
    cardShape: Shape,
    artworkSize: Dp,
    context: android.content.Context,
    rankBadge: String? = null
) {
    val typography = MaterialTheme.typography

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = cardShape,
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle expressive shape watermark matching TotalListeningTimeHeroCard
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 24.dp, y = 24.dp)
                    .size(92.dp)
                    .clip(watermarkShape)
                    .background(accentColor.copy(alpha = 0.14f))
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    ShareCardArtwork(
                        context = context,
                        imageUrl = imageUrl,
                        contentDescription = imageContentDescription,
                        shape = artworkShape,
                        fallbackIconRes = fallbackIconRes,
                        size = artworkSize,
                        placeholderBg = contentColor.copy(alpha = 0.10f),
                        placeholderTint = contentColor.copy(alpha = 0.65f)
                    )
                    if (rankBadge != null) {
                        Box(
                            modifier = Modifier
                                .offset(x = 4.dp, y = (-4).dp)
                                .clip(CircleShape)
                                .background(accentColor)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = rankBadge,
                                style = typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = onAccentColor
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = label,
                            style = typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            ),
                            color = contentColor.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!durationLabel.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(contentColor.copy(alpha = 0.10f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = durationLabel,
                                    style = typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = contentColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Text(
                        text = title,
                        style = typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.2).sp
                        ),
                        color = contentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = contentColor.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareCardArtwork(
    context: android.content.Context,
    imageUrl: String?,
    contentDescription: String,
    shape: Shape,
    fallbackIconRes: Int,
    size: Dp,
    placeholderBg: Color,
    placeholderTint: Color
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(placeholderBg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(fallbackIconRes),
            contentDescription = null,
            tint = placeholderTint,
            modifier = Modifier.size(size * 0.44f)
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
                contentScale = ContentScale.Crop
            )
        }
    }
}
