/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.vivi.R
import com.music.vivi.db.entities.Album
import com.music.vivi.ui.screens.wrapped.components.WrappedChapter
import com.music.vivi.ui.screens.wrapped.components.WrappedHeroPage
import com.music.vivi.ui.screens.wrapped.components.WrappedRankItem
import com.music.vivi.ui.screens.wrapped.components.WrappedRankListPage
import com.music.vivi.ui.screens.wrapped.components.WrappedStatPage
import com.music.vivi.ui.utils.resize

@Composable
fun WrappedTotalAlbumsScreen(uniqueAlbumCount: Int, isVisible: Boolean) {
    WrappedStatPage(
        title = stringResource(id = R.string.wrapped_total_albums_title),
        count = uniqueAlbumCount,
        subtitle = stringResource(id = R.string.wrapped_total_albums_subtitle),
        chapter = WrappedChapter.SECONDARY
    )
}

@Composable
fun WrappedTopAlbumScreen(topAlbum: Album?, isVisible: Boolean) {
    WrappedHeroPage(
        label = stringResource(id = R.string.wrapped_top_album_title),
        title = topAlbum?.title ?: stringResource(id = R.string.wrapped_no_data),
        listeningText = stringResource(
            id = R.string.wrapped_album_listening_time,
            topAlbum?.timeListened?.div(60000) ?: 0
        ),
        artworkUrl = topAlbum?.thumbnailUrl?.resize(512, 512),
        artworkDescription = stringResource(
            id = R.string.album_art_for,
            topAlbum?.title ?: ""
        ),
        artworkShape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun WrappedTop5AlbumsScreen(topAlbums: List<Album>, isVisible: Boolean) {
    WrappedRankListPage(
        title = stringResource(id = R.string.wrapped_top_5_albums_title),
        items = topAlbums.map { album ->
            WrappedRankItem(
                title = album.title,
                subtitle = stringResource(
                    id = R.string.wrapped_album_listening_time_minutes,
                    album.timeListened?.div(60000) ?: 0
                ),
                artworkUrl = album.thumbnailUrl?.resize(128, 128),
                artworkDescription = stringResource(R.string.album_art_for, album.title)
            )
        },
        artworkShape = RoundedCornerShape(12.dp),
        chapter = WrappedChapter.SECONDARY
    )
}
