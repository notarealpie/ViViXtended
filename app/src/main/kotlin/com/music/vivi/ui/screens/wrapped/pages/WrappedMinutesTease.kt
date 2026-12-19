/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped.pages

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.music.vivi.ui.screens.wrapped.MessagePair
import com.music.vivi.ui.screens.wrapped.components.WrappedEmphasizedEasing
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
    val readyToShow = isDataReady && messagePair != null

    LaunchedEffect(isVisible, readyToShow) {
        if (isVisible && readyToShow) {
            delay(3200)
            onNavigateForward()
        }
    }

    val enterEffects = if (reducedMotion) snap<Float>() else tween(durationMillis = 300, easing = WrappedEmphasizedEasing)
    val enterScale = if (reducedMotion) snap<Float>() else tween(durationMillis = 360, easing = WrappedEmphasizedEasing)

    WrappedPageContainer {
        AnimatedContent(
            targetState = isVisible && readyToShow,
            transitionSpec = {
                (fadeIn(enterEffects) + scaleIn(initialScale = 0.94f, animationSpec = enterScale))
                    .togetherWith(fadeOut(enterEffects))
            },
            contentAlignment = Alignment.Center,
            label = "minutesTeaseContent"
        ) { showMessage ->
            if (showMessage) {
                Text(
                    text = messagePair?.tease.orEmpty(),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp,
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
