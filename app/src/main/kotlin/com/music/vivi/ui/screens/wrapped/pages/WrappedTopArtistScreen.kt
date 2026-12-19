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
import com.music.vivi.db.entities.Artist
import com.music.vivi.ui.screens.wrapped.components.WrappedSpotlightPage

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedTopArtistScreen(topArtist: Artist?, isVisible: Boolean) {
    WrappedSpotlightPage(
        title = stringResource(id = R.string.wrapped_top_artist_title),
        imageUrl = topArtist?.artist?.thumbnailUrl,
        imageContentDescription = stringResource(id = R.string.wrapped_top_artist_image_content_description),
        artworkShape = CircleShape,
        sealShape = MaterialShapes.Clover8Leaf.toShape(),
        fallbackIconRes = R.drawable.person,
        heading = topArtist?.artist?.name ?: stringResource(id = R.string.wrapped_no_data),
        detail = stringResource(
            id = R.string.wrapped_top_artist_listening_time,
            topArtist?.timeListened?.div(60000) ?: 0
        ),
        isVisible = isVisible
    )
}
