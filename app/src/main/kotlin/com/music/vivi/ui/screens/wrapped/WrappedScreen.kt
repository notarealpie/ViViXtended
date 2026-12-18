/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.music.vivi.R
import com.music.vivi.ui.screens.wrapped.components.WrappedBackground
import com.music.vivi.ui.screens.wrapped.pages.ConclusionPage
import com.music.vivi.ui.screens.wrapped.pages.PlaylistPage
import com.music.vivi.ui.screens.wrapped.pages.WrappedIntro
import com.music.vivi.ui.screens.wrapped.pages.WrappedMinutesScreen
import com.music.vivi.ui.screens.wrapped.pages.WrappedMinutesTease
import com.music.vivi.ui.screens.wrapped.pages.WrappedTop5AlbumsScreen
import com.music.vivi.ui.screens.wrapped.pages.WrappedTop5ArtistsScreen
import com.music.vivi.ui.screens.wrapped.pages.WrappedTop5SongsScreen
import com.music.vivi.ui.screens.wrapped.pages.WrappedTopAlbumScreen
import com.music.vivi.ui.screens.wrapped.pages.WrappedTopArtistScreen
import com.music.vivi.ui.screens.wrapped.pages.WrappedTopSongScreen
import com.music.vivi.ui.screens.wrapped.pages.WrappedTotalAlbumsScreen
import com.music.vivi.ui.screens.wrapped.pages.WrappedTotalArtistsScreen
import com.music.vivi.ui.screens.wrapped.pages.WrappedTotalSongsScreen
import com.music.vivi.ui.utils.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

sealed class WrappedScreenType {
    object Welcome : WrappedScreenType()
    object MinutesTease : WrappedScreenType()
    object MinutesReveal : WrappedScreenType()
    object TotalSongs : WrappedScreenType()
    object TopSongReveal : WrappedScreenType()
    object Top5Songs : WrappedScreenType()
    object TotalAlbums : WrappedScreenType()
    object TopAlbumReveal : WrappedScreenType()
    object Top5Albums : WrappedScreenType()
    object TotalArtists : WrappedScreenType()
    object TopArtistReveal : WrappedScreenType()
    object Top5Artists : WrappedScreenType()
    object Playlist : WrappedScreenType()
    object Conclusion : WrappedScreenType()
}

@Composable
fun WrappedScreen(navController: NavController) {
    val context = LocalContext.current
    val manager = remember { provideWrappedManager(context) }

    CompositionLocalProvider(LocalWrappedManager provides manager) {
        WrappedScreenContent(navController = navController)
    }
}

@Composable
fun WrappedScreenContent(navController: NavController) {
    val onClose: () -> Unit = {
        navController.previousBackStackEntry?.savedStateHandle?.set("wrapped_seen", true)
        navController.popBackStack()
    }
    BackHandler(onBack = onClose)

    val messagePairSaver = Saver<MessagePair, List<Any>>(
        save = { listOf(it.range.first, it.range.last, it.tease, it.reveal) },
        restore = {
            MessagePair(
                range = (it[0] as Long)..(it[1] as Long),
                tease = it[2] as String,
                reveal = it[3] as String
            )
        }
    )
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val manager = LocalWrappedManager.current
    val audioService = remember { WrappedAudioService(view.context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = rememberReducedMotion()

    DisposableEffect(Unit) {
        val window = (view.context as android.app.Activity).window
        val insetsController = WindowCompat.getInsetsController(window, view)
        insetsController.hide(WindowInsetsCompat.Type.systemBars())

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> audioService.pause()
                Lifecycle.Event.ON_RESUME -> audioService.resume()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            insetsController.show(WindowInsetsCompat.Type.systemBars())
            lifecycleOwner.lifecycle.removeObserver(observer)
            audioService.release()
        }
    }

    val screens = remember {
        listOf(
            WrappedScreenType.Welcome,
            WrappedScreenType.MinutesTease,
            WrappedScreenType.MinutesReveal,
            WrappedScreenType.TotalSongs,
            WrappedScreenType.TopSongReveal,
            WrappedScreenType.Top5Songs,
            WrappedScreenType.TotalAlbums,
            WrappedScreenType.TopAlbumReveal,
            WrappedScreenType.Top5Albums,
            WrappedScreenType.TotalArtists,
            WrappedScreenType.TopArtistReveal,
            WrappedScreenType.Top5Artists,
            WrappedScreenType.Playlist,
            WrappedScreenType.Conclusion
        )
    }
    val pagerState = rememberPagerState(pageCount = { screens.size })
    val state by manager.state.collectAsState()
    val isMuted by audioService.isMuted.collectAsState()
    val messagePair = rememberSaveable(state.totalMinutes, saver = messagePairSaver) {
        WrappedRepository.getMessage(state.totalMinutes)
    }

    LaunchedEffect(Unit) {
        manager.prepare()
    }

    LaunchedEffect(state.trackMap) {
        if (state.trackMap.isNotEmpty()) {
            audioService.prefetchTracks(state.trackMap.values)
        }
    }

    LaunchedEffect(pagerState, state.trackMap) {
        if (state.trackMap.isEmpty()) return@LaunchedEffect

        snapshotFlow { pagerState.currentPage }.distinctUntilChanged().collect { page ->
            val screen = screens.getOrNull(page)
            val currentTrack = state.trackMap[screen]
            audioService.playTrack(currentTrack)

            val nextTrack = screens.drop(page + 1)
                .mapNotNull { state.trackMap[it] }
                .firstOrNull { it != currentTrack }
            if (nextTrack != null) {
                audioService.preloadNext(nextTrack)
            }
        }
    }

    val settledPage = pagerState.settledPage
    val settledScreen = screens[settledPage]
    val slideSpec = remember { tween<Float>(520) }
    var isPaused by remember { mutableStateOf(false) }
    val activeProgress = remember(settledPage) { Animatable(0f) }

    val shouldAutoAdvance = settledScreen !is WrappedScreenType.Welcome &&
        settledScreen !is WrappedScreenType.MinutesTease &&
        settledScreen !is WrappedScreenType.Playlist &&
        settledScreen !is WrappedScreenType.Conclusion

    LaunchedEffect(settledPage, isPaused) {
        if (!shouldAutoAdvance || isPaused) return@LaunchedEffect

        if (reducedMotion) {
            delay(5000)
        } else {
            val remainingMs = ((1f - activeProgress.value) * 5000f).toInt().coerceAtLeast(1)
            activeProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing)
            )
        }
        if (settledPage < screens.lastIndex) {
            pagerState.animateScrollToPage(settledPage + 1, animationSpec = if (reducedMotion) tween(0) else slideSpec)
        }
    }

    WrappedBackground {
        if (state.loadFailed) {
            WrappedLoadError(onRetry = {
                manager.retry()
                scope.launch { manager.prepare() }
            })
            WrappedChrome(
                modifier = Modifier.align(Alignment.TopCenter),
                audioService = audioService,
                isMuted = isMuted,
                progress = null,
                onClose = onClose
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(screens.size) {
                        detectTapGestures(
                            onPress = {
                                isPaused = true
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    isPaused = false
                                }
                            },
                            onTap = { offset ->
                                val page = pagerState.currentPage
                                if (offset.x < size.width * 0.3f) {
                                    if (page > 0) {
                                        scope.launch { pagerState.animateScrollToPage(page - 1, animationSpec = slideSpec) }
                                    }
                                } else if (offset.x > size.width * 0.7f) {
                                    if (page < screens.lastIndex) {
                                        scope.launch { pagerState.animateScrollToPage(page + 1, animationSpec = slideSpec) }
                                    }
                                }
                            }
                        )
                    }
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val isVisible = pagerState.currentPage == page
                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                        .absoluteValue.coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (reducedMotion) {
                                    alpha = 1f
                                } else {
                                    val scale = 1f - (pageOffset * 0.06f)
                                    scaleX = scale
                                    scaleY = scale
                                    alpha = 1f - (pageOffset * 0.35f)
                                }
                            }
                    ) {
                        when (screens[page]) {
                            is WrappedScreenType.Welcome -> WrappedIntro {
                                scope.launch { pagerState.animateScrollToPage(1, animationSpec = slideSpec) }
                            }
                            is WrappedScreenType.MinutesTease -> WrappedMinutesTease(
                                messagePair = messagePair,
                                onNavigateForward = {
                                    if (pagerState.currentPage == screens.indexOf(WrappedScreenType.MinutesTease)) {
                                        scope.launch { pagerState.animateScrollToPage(2, animationSpec = slideSpec) }
                                    }
                                },
                                isDataReady = state.isDataReady,
                                isVisible = isVisible
                            )
                            is WrappedScreenType.MinutesReveal -> WrappedMinutesScreen(
                                messagePair = messagePair,
                                totalMinutes = state.totalMinutes,
                                isVisible = isVisible
                            )
                            is WrappedScreenType.TotalSongs -> WrappedTotalSongsScreen(
                                uniqueSongCount = state.uniqueSongCount,
                                isVisible = isVisible
                            )
                            is WrappedScreenType.TopSongReveal -> WrappedTopSongScreen(
                                topSong = state.topSongs.firstOrNull(),
                                isVisible = isVisible
                            )
                            is WrappedScreenType.Top5Songs -> WrappedTop5SongsScreen(
                                topSongs = state.topSongs.take(5),
                                isVisible = isVisible
                            )
                            is WrappedScreenType.TotalAlbums -> WrappedTotalAlbumsScreen(
                                uniqueAlbumCount = state.totalAlbums,
                                isVisible = isVisible
                            )
                            is WrappedScreenType.TopAlbumReveal -> WrappedTopAlbumScreen(
                                topAlbum = state.topAlbum,
                                isVisible = isVisible
                            )
                            is WrappedScreenType.Top5Albums -> WrappedTop5AlbumsScreen(
                                topAlbums = state.top5Albums,
                                isVisible = isVisible
                            )
                            is WrappedScreenType.TotalArtists -> WrappedTotalArtistsScreen(
                                uniqueArtistCount = state.uniqueArtistCount,
                                isVisible = isVisible
                            )
                            is WrappedScreenType.TopArtistReveal -> WrappedTopArtistScreen(
                                topArtist = state.topArtists.firstOrNull(),
                                isVisible = isVisible
                            )
                            is WrappedScreenType.Top5Artists -> WrappedTop5ArtistsScreen(
                                topArtists = state.topArtists,
                                isVisible = isVisible
                            )
                            is WrappedScreenType.Playlist -> PlaylistPage(isVisible = isVisible)
                            is WrappedScreenType.Conclusion -> ConclusionPage(
                                state = state,
                                isVisible = isVisible,
                                onClose = onClose
                            )
                        }
                    }
                }

                WrappedChrome(
                    modifier = Modifier.align(Alignment.TopCenter),
                    audioService = audioService,
                    progress = if (shouldAutoAdvance) {
                        if (reducedMotion) 1f else activeProgress.value
                    } else 1f,
                    currentStep = settledPage,
                    totalSteps = screens.size,
                    isMuted = isMuted,
                    onClose = onClose
                )
            }
        }
    }
}

@Composable
private fun WrappedChrome(
    audioService: WrappedAudioService,
    modifier: Modifier = Modifier,
    currentStep: Int = 0,
    totalSteps: Int = 0,
    progress: Float?,
    isMuted: Boolean,
    onClose: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (progress != null && totalSteps > 0) {
            StoryProgressBar(
                totalSteps = totalSteps,
                currentStep = currentStep,
                currentStepProgress = progress
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Text(
                    text = WrappedConstants.YEAR.toString(),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLargeEmphasized
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(
                    onClick = { audioService.toggleMute() },
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    val icon = if (isMuted) R.drawable.volume_off else R.drawable.volume_up
                    val label = stringResource(if (isMuted) R.string.unmute else R.string.mute)
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = label,
                        modifier = Modifier.size(22.dp)
                    )
                }

                FilledTonalIconButton(
                    onClick = onClose,
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = stringResource(R.string.close),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StoryProgressBar(
    totalSteps: Int,
    currentStep: Int,
    currentStepProgress: Float
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (index in 0 until totalSteps) {
            val fillFraction = when {
                index < currentStep -> 1f
                index == currentStep -> currentStepProgress.coerceIn(0f, 1f)
                else -> 0f
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = fillFraction
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}

@Composable
private fun WrappedLoadError(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.error),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.wrapped_load_failed_title),
            style = MaterialTheme.typography.headlineSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.wrapped_load_failed_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        FilledTonalButton(
            onClick = onRetry,
            shapes = ButtonDefaults.shapes(),
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.try_again),
                style = MaterialTheme.typography.labelLargeEmphasized
            )
        }
    }
}
