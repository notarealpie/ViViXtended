/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.music.vivi.R
import com.music.vivi.db.entities.SongWithStats
import com.music.vivi.ui.screens.wrapped.components.WrappedTop5Item
import com.music.vivi.ui.screens.wrapped.components.WrappedTop5Page

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedTop5SongsScreen(topSongs: List<SongWithStats>, isVisible: Boolean) {
    val albumArtDesc = stringResource(id = R.string.wrapped_top_song_album_art_content_description)

    WrappedTop5Page(
        title = stringResource(id = R.string.wrapped_top_5_songs_title),
        items = topSongs.map { song ->
            WrappedTop5Item(
                key = song.id,
                title = song.title,
                subtitle = song.artistName.orEmpty(),
                imageUrl = song.thumbnailUrl,
                imageContentDescription = albumArtDesc
            )
        },
        artworkShape = RoundedCornerShape(14.dp),
        sealShape = MaterialShapes.Sunny.toShape(),
        fallbackIconRes = R.drawable.music_note,
        isVisible = isVisible
    )
}
