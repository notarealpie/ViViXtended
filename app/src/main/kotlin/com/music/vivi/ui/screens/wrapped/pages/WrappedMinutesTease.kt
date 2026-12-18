/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import com.music.vivi.ui.screens.wrapped.MessagePair
import com.music.vivi.ui.screens.wrapped.components.WrappedPageContainer
import com.music.vivi.ui.utils.rememberReducedMotion
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedMinutesTease(
    messagePair: MessagePair?,
    onNavigateForward: () -> Unit,
    isDataReady: Boolean,
    isVisible: Boolean
) {
    val reducedMotion = rememberReducedMotion()
    val motionScheme = MaterialTheme.motionScheme
    val readyToShow = isDataReady && messagePair != null

    LaunchedEffect(isVisible, readyToShow) {
        if (isVisible && readyToShow) {
            delay(3200)
            onNavigateForward()
        }
    }

    val enterEffects = if (reducedMotion) snap() else motionScheme.defaultEffectsSpec<Float>()
    val enterScale = if (reducedMotion) snap() else motionScheme.defaultSpatialSpec<Float>()

    WrappedPageContainer {
        AnimatedContent(
            targetState = isVisible && readyToShow,
            transitionSpec = {
                (fadeIn(enterEffects) + scaleIn(initialScale = 0.9f, animationSpec = enterScale))
                    .togetherWith(fadeOut(enterEffects))
            },
            contentAlignment = Alignment.Center,
            label = "minutesTeaseContent"
        ) { showMessage ->
            if (showMessage) {
                Text(
                    text = messagePair?.tease.orEmpty(),
                    style = MaterialTheme.typography.headlineLargeEmphasized.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                )
            } else {
                ContainedLoadingIndicator(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    indicatorColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}
