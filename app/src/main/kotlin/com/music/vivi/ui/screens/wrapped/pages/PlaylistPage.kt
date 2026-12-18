/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.music.vivi.R
import com.music.vivi.ui.screens.wrapped.LocalWrappedManager
import com.music.vivi.ui.screens.wrapped.PlaylistCreationState
import com.music.vivi.ui.screens.wrapped.WrappedConstants
import com.music.vivi.ui.screens.wrapped.components.WrappedChapter
import com.music.vivi.ui.screens.wrapped.components.WrappedPage
import com.music.vivi.ui.screens.wrapped.components.colors
import kotlin.random.Random

@Composable
fun PlaylistPage(isVisible: Boolean = true) {
    val manager = LocalWrappedManager.current
    val state by manager.state.collectAsState()
    val playlistCreationState = state.playlistCreationState
    val colors = WrappedChapter.SECONDARY.colors()

    val (playlistImageRes, playlistImageName) = remember {
        if (Random.nextBoolean()) {
            Pair(R.drawable.wrappedtwo, "wrappedtwo")
        } else {
            Pair(R.drawable.newwrapped, "newwrapped")
        }
    }

    WrappedPage {
        Text(
            text = stringResource(R.string.wrapped_playlist_ready),
            style = MaterialTheme.typography.headlineMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = colors.container,
            contentColor = colors.onContainer
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = playlistImageRes),
                    contentDescription = stringResource(R.string.album_cover_desc),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(20.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.wrapped_playlist_title, WrappedConstants.YEAR),
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    textAlign = TextAlign.Center
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = {
                if (playlistCreationState == PlaylistCreationState.Idle) {
                    manager.createPlaylist(playlistImageName)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shapes = ButtonDefaults.shapes(),
            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 16.dp)
        ) {
            when (playlistCreationState) {
                is PlaylistCreationState.Idle -> Text(
                    text = stringResource(R.string.wrapped_create_playlist),
                    style = MaterialTheme.typography.labelLargeEmphasized
                )
                is PlaylistCreationState.Creating -> LoadingIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
                is PlaylistCreationState.Failed -> Text(
                    text = stringResource(R.string.wrapped_create_playlist),
                    style = MaterialTheme.typography.labelLargeEmphasized
                )
                is PlaylistCreationState.Success -> {
                    Icon(
                        painter = painterResource(R.drawable.check),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.wrapped_playlist_saved),
                        style = MaterialTheme.typography.labelLargeEmphasized
                    )
                }
            }
        }
        if (playlistCreationState == PlaylistCreationState.Failed) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.wrapped_playlist_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        }
    }
}
