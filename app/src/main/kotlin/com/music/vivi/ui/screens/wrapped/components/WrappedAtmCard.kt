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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.music.vivi.R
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
    val softBurstShape = MaterialShapes.SoftBurst.toShape()
    val sunnyShape = MaterialShapes.Sunny.toShape()
    val archShape = MaterialShapes.Arch.toShape()
    val clover8Shape = MaterialShapes.Clover8Leaf.toShape()

    val noData = stringResource(R.string.wrapped_no_data)
    val topSong = state.topSongs.firstOrNull()
    val topAlbum = state.topAlbum
    val topArtist = state.topArtists.firstOrNull()

    val topSongTitle = topSong?.title ?: noData
    val topSongArtist = topSong?.artistName.orEmpty()
    val topAlbumTitle = topAlbum?.title ?: noData
    val topArtistName = topArtist?.artist?.name ?: noData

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
            .widthIn(max = 400.dp)
            .wrapContentHeight(),
        shape = outerShape,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.6f)),
        color = colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colorScheme.surfaceContainerHigh,
                            colorScheme.surfaceContainerLowest
                        )
                    )
                )
                .padding(WrappedSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(WrappedSpacing.Md)
        ) {
            // 1. Header: static brand emblem + app name + year pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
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
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.wrapped_intro_title),
                        style = typography.titleMediumEmphasized,
                        color = colorScheme.onSurface
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = colorScheme.primary,
                    contentColor = colorScheme.onPrimary
                ) {
                    Text(
                        text = "${WrappedConstants.YEAR}",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        style = typography.labelMediumEmphasized.copy(
                            fontFeatureSettings = "tnum"
                        )
                    )
                }
            }

            // 2. Hero Listening Time block
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colorScheme.primaryContainer,
                contentColor = colorScheme.onPrimaryContainer
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = 28.dp, y = 8.dp)
                            .size(120.dp)
                            .clip(softBurstShape)
                            .background(colorScheme.primary.copy(alpha = 0.16f))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.wrapped_card_listen_time),
                            style = typography.labelSmallEmphasized,
                            color = colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = state.totalMinutes.toString(),
                                style = typography.displayMediumEmphasized.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text(
                                text = stringResource(R.string.wrapped_card_minutes_unit),
                                style = typography.labelLargeEmphasized,
                                color = colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                    }
                }
            }

            // 3. Connected Top-3 Bento Showcase (Top Song, Top Album, Top Artist)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Top Song (full-width row)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                    color = colorScheme.surfaceContainerHighest,
                    contentColor = colorScheme.onSurface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShareCardArtwork(
                            context = context,
                            imageUrl = topSong?.thumbnailUrl?.resize(256, 256),
                            contentDescription = stringResource(R.string.wrapped_top_song_album_art_content_description),
                            shape = sunnyShape,
                            fallbackIconRes = R.drawable.music_note
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.wrapped_card_top_song),
                                style = typography.labelSmallEmphasized,
                                color = colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = topSongTitle,
                                style = typography.titleMediumEmphasized,
                                color = colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (topSongArtist.isNotBlank()) {
                                Text(
                                    text = topSongArtist,
                                    style = typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Top Album + Top Artist (2-column connected row)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 8.dp),
                        color = colorScheme.surfaceContainerHighest,
                        contentColor = colorScheme.onSurface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ShareCardArtwork(
                                context = context,
                                imageUrl = topAlbum?.thumbnailUrl?.resize(256, 256),
                                contentDescription = stringResource(R.string.album_art_for, topAlbumTitle),
                                shape = archShape,
                                fallbackIconRes = R.drawable.album
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.wrapped_card_top_album),
                                style = typography.labelSmallEmphasized,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = topAlbumTitle,
                                style = typography.titleSmallEmphasized,
                                color = colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 24.dp),
                        color = colorScheme.surfaceContainerHighest,
                        contentColor = colorScheme.onSurface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ShareCardArtwork(
                                context = context,
                                imageUrl = topArtist?.artist?.thumbnailUrl?.resize(256, 256),
                                contentDescription = stringResource(R.string.wrapped_artist_image_content_description),
                                shape = clover8Shape,
                                fallbackIconRes = R.drawable.person
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.wrapped_card_top_artist),
                                style = typography.labelSmallEmphasized,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = topArtistName,
                                style = typography.titleSmallEmphasized,
                                color = colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 4. Compact Footer: scannable QR code + app/year line
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                Text(
                    text = "${stringResource(R.string.wrapped_intro_title)} \u2022 ${WrappedConstants.YEAR}",
                    style = typography.labelMediumEmphasized.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
    fallbackIconRes: Int
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(shape)
            .background(colorScheme.surfaceContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(fallbackIconRes),
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(28.dp)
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
