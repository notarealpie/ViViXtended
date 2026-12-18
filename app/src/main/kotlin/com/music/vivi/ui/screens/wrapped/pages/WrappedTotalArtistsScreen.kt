/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.music.vivi.R
import com.music.vivi.ui.screens.wrapped.components.WrappedChapter
import com.music.vivi.ui.screens.wrapped.components.WrappedStatPage

@Composable
fun WrappedTotalArtistsScreen(
    uniqueArtistCount: Int,
    isVisible: Boolean
) {
    WrappedStatPage(
        title = stringResource(id = R.string.wrapped_total_artists_title),
        count = uniqueArtistCount,
        subtitle = stringResource(id = R.string.wrapped_total_artists_subtitle),
        chapter = WrappedChapter.TERTIARY
    )
}
