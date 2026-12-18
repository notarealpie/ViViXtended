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
import com.music.vivi.ui.screens.wrapped.components.WrappedHeroPage

@Composable
fun WrappedTopSongScreen(topSong: SongWithStats?, isVisible: Boolean) {
    WrappedHeroPage(
        label = stringResource(id = R.string.wrapped_top_song_title),
        title = topSong?.title ?: stringResource(id = R.string.wrapped_no_data),
        listeningText = stringResource(
            id = R.string.wrapped_top_song_listening_time,
            topSong?.timeListened?.div(60000) ?: 0
        ),
        artworkUrl = topSong?.thumbnailUrl,
        artworkDescription = stringResource(id = R.string.wrapped_top_song_album_art_content_description),
        artworkShape = RoundedCornerShape(24.dp)
    )
}
