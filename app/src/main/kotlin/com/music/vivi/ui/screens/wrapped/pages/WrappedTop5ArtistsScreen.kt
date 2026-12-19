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
import com.music.vivi.ui.screens.wrapped.components.WrappedTop5Item
import com.music.vivi.ui.screens.wrapped.components.WrappedTop5Page

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedTop5ArtistsScreen(topArtists: List<Artist>, isVisible: Boolean) {
    val artistImageDesc = stringResource(id = R.string.wrapped_artist_image_content_description)

    WrappedTop5Page(
        title = stringResource(id = R.string.wrapped_top_5_artists_title),
        items = topArtists.map { artist ->
            WrappedTop5Item(
                key = artist.id,
                title = artist.artist.name,
                subtitle = stringResource(id = R.string.wrapped_artist_listening_time, (artist.timeListened ?: 0) / 60000),
                imageUrl = artist.artist.thumbnailUrl,
                imageContentDescription = artistImageDesc
            )
        },
        artworkShape = CircleShape,
        sealShape = MaterialShapes.Clover8Leaf.toShape(),
        fallbackIconRes = R.drawable.person,
        isVisible = isVisible
    )
}
