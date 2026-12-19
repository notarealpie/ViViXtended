/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.music.vivi.R
import com.music.vivi.ui.screens.wrapped.components.WrappedBackground
import com.music.vivi.ui.screens.wrapped.components.WrappedSpacing
import com.music.vivi.ui.screens.wrapped.components.rememberWrappedChapterColorSchemes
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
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
    val chapterSchemes = rememberWrappedChapterColorSchemes(screens)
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

    val currentPage = pagerState.currentPage
    val settledPage = pagerState.settledPage
    val currentScreen = screens[currentPage]
    val settledScreen = screens[settledPage]
    val activeChapterScheme = chapterSchemes.getValue(currentScreen)
    val slideSpec: FiniteAnimationSpec<Float> = if (reducedMotion) {
        snap()
    } else {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
    }
    val currentSlideSpec by rememberUpdatedState(slideSpec)

    var isHoldPaused by remember { mutableStateOf(false) }
    var isManuallyPaused by remember { mutableStateOf(false) }
    val isPaused = isHoldPaused || isManuallyPaused
    val activeProgress = remember(settledPage) { Animatable(0f) }

    val shouldAutoAdvance = settledScreen !is WrappedScreenType.Welcome &&
        settledScreen !is WrappedScreenType.MinutesTease &&
        settledScreen !is WrappedScreenType.Playlist &&
        settledScreen !is WrappedScreenType.Conclusion

    val showBottomControls = currentScreen !is WrappedScreenType.Welcome &&
        currentScreen !is WrappedScreenType.MinutesTease &&
        currentScreen !is WrappedScreenType.Playlist &&
        currentScreen !is WrappedScreenType.Conclusion

    LaunchedEffect(settledPage, isPaused) {
        if (!shouldAutoAdvance || isPaused) return@LaunchedEffect

        val remainingMs = ((1f - activeProgress.value) * 5000f).toInt().coerceAtLeast(1)
        activeProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing)
        )
        if (activeProgress.value >= 1f && settledPage < screens.lastIndex) {
            pagerState.animateScrollToPage(settledPage + 1, animationSpec = currentSlideSpec)
        }
    }

    MaterialTheme(colorScheme = activeChapterScheme) {
        WrappedBackground(
            accentColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.tertiary
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(screens.size) {
                        detectTapGestures(
                            onPress = {
                                isHoldPaused = true
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    isHoldPaused = false
                                }
                            },
                            onTap = { offset ->
                                val page = pagerState.currentPage
                                if (offset.x < size.width * 0.28f) {
                                    if (page > 0) {
                                        scope.launch {
                                            pagerState.animateScrollToPage(page - 1, animationSpec = currentSlideSpec)
                                        }
                                    }
                                } else if (offset.x > size.width * 0.72f) {
                                    if (page < screens.lastIndex) {
                                        scope.launch {
                                            pagerState.animateScrollToPage(page + 1, animationSpec = currentSlideSpec)
                                        }
                                    }
                                }
                            }
                        )
                    }
            ) {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val screen = screens[page]
                    val pageColorScheme = chapterSchemes.getValue(screen)
                    val isVisible = currentPage == page

                    MaterialTheme(colorScheme = pageColorScheme) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                // Read pager offset only in graphicsLayer so swiping causes zero recompositions.
                                .graphicsLayer {
                                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                        .absoluteValue
                                        .coerceIn(0f, 1f)
                                    val scale = 1f - (pageOffset * 0.03f)
                                    scaleX = scale
                                    scaleY = scale
                                }
                        ) {
                            when (screen) {
                                is WrappedScreenType.Welcome -> WrappedIntro(
                                    isVisible = isVisible,
                                    isPaused = isPaused,
                                    onNext = {
                                        scope.launch {
                                            pagerState.animateScrollToPage(1, animationSpec = currentSlideSpec)
                                        }
                                    }
                                )
                                is WrappedScreenType.MinutesTease -> WrappedMinutesTease(
                                    messagePair = messagePair,
                                    onNavigateForward = {
                                        if (pagerState.currentPage == screens.indexOf(WrappedScreenType.MinutesTease)) {
                                            scope.launch {
                                                pagerState.animateScrollToPage(2, animationSpec = currentSlideSpec)
                                            }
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
                                    isVisible = isVisible,
                                    isPaused = isPaused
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
                }

                // Story Chrome: Expressive Progress Bar + Tonal Header Controls (48dp touch targets)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .safeDrawingPadding()
                        .padding(horizontal = WrappedSpacing.Md, vertical = 12.dp)
                ) {
                    StoryProgressBar(
                        totalSteps = screens.size,
                        currentStep = currentPage,
                        progressProvider = {
                            when {
                                currentPage != settledPage -> 0f
                                shouldAutoAdvance -> activeProgress.value
                                else -> 1f
                            }
                        },
                        isPaused = isPaused,
                        reducedMotion = reducedMotion
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.84f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "${WrappedConstants.YEAR} \u2022 ${currentPage + 1}/${screens.size}",
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(WrappedSpacing.Sm)) {
                            FilledTonalIconButton(
                                onClick = { audioService.toggleMute() },
                                shapes = IconButtonDefaults.shapes(),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.84f),
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.size(48.dp)
                            ) {
                                val icon = if (isMuted) R.drawable.volume_off else R.drawable.volume_up
                                val descRes = if (isMuted) R.string.unmute else R.string.mute
                                Icon(
                                    painter = painterResource(icon),
                                    contentDescription = stringResource(descRes),
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            FilledTonalIconButton(
                                onClick = onClose,
                                shapes = IconButtonDefaults.shapes(),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.84f),
                                    contentColor = MaterialTheme.colorScheme.onSurface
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

                // Intuitive Floating M3E Story Controls Pill on non-CTA slides
                AnimatedVisibility(
                    visible = showBottomControls,
                    enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                        slideInVertically(
                            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                        ) { it / 2 },
                    exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .safeDrawingPadding()
                        .padding(bottom = 16.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.86f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (currentPage > 0) {
                                        scope.launch {
                                            pagerState.animateScrollToPage(currentPage - 1, animationSpec = currentSlideSpec)
                                        }
                                    }
                                },
                                enabled = currentPage > 0,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_nav_chevron_left),
                                    contentDescription = stringResource(R.string.previous),
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { isManuallyPaused = !isManuallyPaused },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = if (isPaused) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    contentColor = if (isPaused) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                ),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    painter = painterResource(if (isPaused) R.drawable.play else R.drawable.pause),
                                    contentDescription = stringResource(if (isPaused) R.string.play else R.string.pause),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (currentPage < screens.lastIndex) {
                                        scope.launch {
                                            pagerState.animateScrollToPage(currentPage + 1, animationSpec = currentSlideSpec)
                                        }
                                    }
                                },
                                enabled = currentPage < screens.lastIndex,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_nav_chevron_right),
                                    contentDescription = stringResource(R.string.next),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StoryProgressBar(
    totalSteps: Int,
    currentStep: Int,
    progressProvider: () -> Float,
    isPaused: Boolean,
    reducedMotion: Boolean
) {
    val heightSpec: FiniteAnimationSpec<Dp> = if (reducedMotion) {
        snap()
    } else {
        tween(durationMillis = 200, easing = FastOutSlowInEasing)
    }
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.20f)
    val completedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f)
    val activeColor = MaterialTheme.colorScheme.primary.copy(alpha = if (isPaused) 0.60f else 1f)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(WrappedSpacing.Xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (index in 0 until totalSteps) {
            val isActive = index == currentStep
            val segmentHeight by animateDpAsState(
                targetValue = if (isActive) 5.dp else 3.dp,
                animationSpec = heightSpec,
                label = "progressHeight"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(segmentHeight)
                    .clip(RoundedCornerShape(50))
                    .background(trackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = when {
                                index < currentStep -> 1f
                                isActive -> progressProvider().coerceIn(0f, 1f)
                                else -> 0f
                            }
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .background(if (isActive) activeColor else completedColor)
                )
            }
        }
    }
}
