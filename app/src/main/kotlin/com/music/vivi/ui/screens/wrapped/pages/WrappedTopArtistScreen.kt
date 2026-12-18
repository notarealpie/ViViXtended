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
import com.music.vivi.ui.screens.wrapped.components.WrappedHeroPage

@Composable
fun WrappedTopArtistScreen(topArtist: Artist?, isVisible: Boolean) {
    WrappedHeroPage(
        label = stringResource(id = R.string.wrapped_top_artist_title),
        title = topArtist?.artist?.name ?: stringResource(id = R.string.wrapped_no_data),
        listeningText = stringResource(
            id = R.string.wrapped_top_artist_listening_time,
            topArtist?.timeListened?.div(60000) ?: 0
        ),
        artworkUrl = topArtist?.artist?.thumbnailUrl,
        artworkDescription = stringResource(id = R.string.wrapped_top_artist_image_content_description),
        artworkShape = CircleShape
    )
}
