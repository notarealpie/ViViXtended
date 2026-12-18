/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.music.vivi.R
import com.music.vivi.db.entities.Artist
import com.music.vivi.ui.screens.wrapped.components.WrappedChapter
import com.music.vivi.ui.screens.wrapped.components.WrappedRankItem
import com.music.vivi.ui.screens.wrapped.components.WrappedRankListPage

@Composable
fun WrappedTop5ArtistsScreen(topArtists: List<Artist>, isVisible: Boolean) {
    WrappedRankListPage(
        title = stringResource(id = R.string.wrapped_top_5_artists_title),
        items = topArtists.map { artist ->
            WrappedRankItem(
                title = artist.artist.name,
                subtitle = stringResource(
                    id = R.string.wrapped_artist_listening_time,
                    (artist.timeListened ?: 0) / 60000
                ),
                artworkUrl = artist.artist.thumbnailUrl,
                artworkDescription = stringResource(id = R.string.wrapped_artist_image_content_description)
            )
        },
        artworkShape = CircleShape,
        chapter = WrappedChapter.TERTIARY
    )
}
