/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.music.vivi.R
import com.music.vivi.db.entities.SongWithStats
import com.music.vivi.ui.component.rememberMorphingArtworkShape
import com.music.vivi.ui.screens.wrapped.components.WrappedSpotlightPage

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedTopSongScreen(
    topSong: SongWithStats?,
    isVisible: Boolean,
    isPaused: Boolean = false
) {
    val artworkShape = rememberMorphingArtworkShape(
        enabled = true,
        isPlaying = isVisible && !isPaused,
        fallbackShape = MaterialShapes.Sunny.toShape()
    )

    WrappedSpotlightPage(
        title = stringResource(id = R.string.wrapped_top_song_title),
        imageUrl = topSong?.thumbnailUrl,
        imageContentDescription = stringResource(id = R.string.wrapped_top_song_album_art_content_description),
        artworkShape = artworkShape,
        sealShape = CircleShape,
        fallbackIconRes = R.drawable.music_note,
        heading = topSong?.title ?: stringResource(id = R.string.wrapped_no_data),
        detail = stringResource(
            id = R.string.wrapped_top_song_listening_time,
            topSong?.timeListened?.div(60000) ?: 0
        ),
        isVisible = isVisible
    )
}
