/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.music.vivi.R
import com.music.vivi.db.entities.Album
import com.music.vivi.ui.screens.wrapped.components.WrappedSpotlightPage
import com.music.vivi.ui.screens.wrapped.components.WrappedStatCounterPage
import com.music.vivi.ui.screens.wrapped.components.WrappedTop5Item
import com.music.vivi.ui.screens.wrapped.components.WrappedTop5Page
import com.music.vivi.ui.utils.resize

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedTotalAlbumsScreen(uniqueAlbumCount: Int, isVisible: Boolean) {
    WrappedStatCounterPage(
        value = uniqueAlbumCount.toLong(),
        isVisible = isVisible,
        badgeShape = MaterialShapes.Arch.toShape(),
        badgeIconRes = R.drawable.album,
        titleContent = {
            Text(
                text = stringResource(R.string.wrapped_total_albums_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            )
        },
        subtitleContent = {
            Text(
                text = stringResource(R.string.wrapped_total_albums_subtitle),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center
                )
            )
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedTopAlbumScreen(topAlbum: Album?, isVisible: Boolean) {
    WrappedSpotlightPage(
        title = stringResource(R.string.wrapped_top_album_title),
        imageUrl = topAlbum?.thumbnailUrl?.resize(512, 512),
        imageContentDescription = stringResource(R.string.album_art_for, topAlbum?.title.orEmpty()),
        artworkShape = RoundedCornerShape(28.dp),
        sealShape = MaterialShapes.Arch.toShape(),
        fallbackIconRes = R.drawable.album,
        heading = topAlbum?.title ?: stringResource(id = R.string.wrapped_no_data),
        detail = stringResource(R.string.wrapped_album_listening_time, topAlbum?.timeListened?.div(60000) ?: 0),
        isVisible = isVisible
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedTop5AlbumsScreen(topAlbums: List<Album>, isVisible: Boolean) {
    val noData = stringResource(R.string.wrapped_no_data)
    WrappedTop5Page(
        title = stringResource(R.string.wrapped_top_5_albums_title),
        items = topAlbums.map { album ->
            WrappedTop5Item(
                key = album.id,
                title = album.title.ifBlank { noData },
                subtitle = stringResource(R.string.wrapped_album_listening_time_minutes, album.timeListened?.div(60000) ?: 0),
                imageUrl = album.thumbnailUrl?.resize(128, 128),
                imageContentDescription = stringResource(R.string.album_art_for, album.title)
            )
        },
        artworkShape = RoundedCornerShape(14.dp),
        sealShape = MaterialShapes.Arch.toShape(),
        fallbackIconRes = R.drawable.album,
        isVisible = isVisible
    )
}
