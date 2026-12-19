/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.music.vivi.R
import com.music.vivi.ui.screens.wrapped.components.WrappedStatCounterPage

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedTotalArtistsScreen(
    uniqueArtistCount: Int,
    isVisible: Boolean
) {
    WrappedStatCounterPage(
        value = uniqueArtistCount.toLong(),
        isVisible = isVisible,
        badgeShape = MaterialShapes.Clover8Leaf.toShape(),
        badgeIconRes = R.drawable.person,
        titleContent = {
            Text(
                text = stringResource(id = R.string.wrapped_total_artists_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            )
        },
        subtitleContent = {
            Text(
                text = stringResource(id = R.string.wrapped_total_artists_subtitle),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    textAlign = TextAlign.Center
                )
            )
        }
    )
}
