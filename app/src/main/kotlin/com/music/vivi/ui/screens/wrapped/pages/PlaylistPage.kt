/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.vivi.R
import com.music.vivi.ui.screens.wrapped.LocalWrappedManager
import com.music.vivi.ui.screens.wrapped.PlaylistCreationState
import com.music.vivi.ui.screens.wrapped.WrappedConstants
import com.music.vivi.ui.screens.wrapped.components.AutoResizingText
import com.music.vivi.ui.screens.wrapped.components.WrappedPageContainer
import com.music.vivi.ui.screens.wrapped.components.WrappedSpacing
import com.music.vivi.ui.screens.wrapped.components.wrappedEffectsSpec
import com.music.vivi.ui.screens.wrapped.components.wrappedScaleSpec
import com.music.vivi.ui.screens.wrapped.components.wrappedSpatialSpec
import com.music.vivi.ui.utils.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlin.random.Random

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlaylistPage(isVisible: Boolean = true) {
    val manager = LocalWrappedManager.current
    val state by manager.state.collectAsState()
    val playlistCreationState = state.playlistCreationState
    val reducedMotion = rememberReducedMotion()

    val (playlistImageRes, playlistImageName) = remember {
        if (Random.nextBoolean()) {
            Pair(R.drawable.wrappedtwo, "wrappedtwo")
        } else {
            Pair(R.drawable.newwrapped, "newwrapped")
        }
    }

    var revealStage by remember { mutableIntStateOf(0) }
    LaunchedEffect(isVisible, reducedMotion) {
        if (!isVisible) return@LaunchedEffect
        if (reducedMotion) {
            revealStage = 3
        } else if (revealStage < 3) {
            revealStage = 1
            delay(55)
            revealStage = 2
            delay(70)
            revealStage = 3
        }
    }

    val enterSpatial = wrappedSpatialSpec(reducedMotion)
    val enterScale = wrappedScaleSpec(reducedMotion)
    val enterEffects = wrappedEffectsSpec(reducedMotion)
    val puffyShape = MaterialShapes.Puffy.toShape()

    WrappedPageContainer {
        AnimatedVisibility(
            visible = revealStage >= 1,
            enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { -12 }
        ) {
            AutoResizingText(
                text = stringResource(R.string.wrapped_playlist_ready),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            )
        }

        Spacer(modifier = Modifier.height(WrappedSpacing.Lg))

        AnimatedVisibility(
            visible = revealStage >= 2,
            enter = fadeIn(enterEffects) + scaleIn(initialScale = 0.94f, animationSpec = enterScale)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 28.dp, y = 24.dp)
                            .size(124.dp)
                            .clip(puffyShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(WrappedSpacing.Lg),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(id = playlistImageRes),
                            contentDescription = stringResource(R.string.album_cover_desc),
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(24.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = stringResource(R.string.wrapped_playlist_title, WrappedConstants.YEAR),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(WrappedSpacing.Xl))

        AnimatedVisibility(
            visible = revealStage >= 3,
            enter = fadeIn(enterEffects) + slideInVertically(enterSpatial) { 16 }
        ) {
            Button(
                onClick = {
                    if (playlistCreationState == PlaylistCreationState.Idle) {
                        manager.createPlaylist(playlistImageName)
                    }
                },
                enabled = playlistCreationState != PlaylistCreationState.Creating,
                shapes = ButtonDefaults.shapes(
                    shape = CircleShape,
                    pressedShape = RoundedCornerShape(16.dp)
                ),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                    disabledContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 0.dp),
                modifier = Modifier.height(56.dp)
            ) {
                AnimatedContent(
                    targetState = playlistCreationState,
                    transitionSpec = {
                        (fadeIn(enterEffects) + scaleIn(initialScale = 0.85f, animationSpec = enterScale))
                            .togetherWith(fadeOut(enterEffects))
                    },
                    label = "playlistButtonContent"
                ) { currentState ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        when (currentState) {
                            is PlaylistCreationState.Idle -> {
                                Icon(
                                    painter = painterResource(R.drawable.playlist_add),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(WrappedSpacing.Sm))
                                Text(
                                    text = stringResource(R.string.wrapped_create_playlist),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            is PlaylistCreationState.Creating -> {
                                LoadingIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            is PlaylistCreationState.Success -> {
                                Icon(
                                    painter = painterResource(R.drawable.check),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(WrappedSpacing.Sm))
                                Text(
                                    text = stringResource(R.string.wrapped_playlist_saved),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
