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
import com.music.vivi.db.entities.SongWithStats
import com.music.vivi.ui.screens.wrapped.components.WrappedChapter
import com.music.vivi.ui.screens.wrapped.components.WrappedRankItem
import com.music.vivi.ui.screens.wrapped.components.WrappedRankListPage

@Composable
fun WrappedTop5SongsScreen(topSongs: List<SongWithStats>, isVisible: Boolean) {
    val chapter = WrappedChapter.PRIMARY
    WrappedRankListPage(
        title = stringResource(id = R.string.wrapped_top_5_songs_title),
        items = topSongs.map { song ->
            WrappedRankItem(
                title = song.title,
                subtitle = song.artistName,
                artworkUrl = song.thumbnailUrl,
                artworkDescription = stringResource(id = R.string.wrapped_top_song_album_art_content_description)
            )
        },
        artworkShape = RoundedCornerShape(12.dp),
        chapter = chapter
    )
}
