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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.ui.screens.wrapped.components.WrappedBackground
import com.music.vivi.ui.screens.wrapped.components.WrappedSpacing
import com.music.vivi.ui.screens.wrapped.components.rememberWrappedPageSchemes
import com.music.vivi.ui.screens.wrapped.pages.WrappedAlbumsPage
import com.music.vivi.ui.screens.wrapped.pages.WrappedEmptyView
import com.music.vivi.ui.screens.wrapped.pages.WrappedErrorView
import com.music.vivi.ui.screens.wrapped.pages.WrappedIntroPage
import com.music.vivi.ui.screens.wrapped.pages.WrappedLoadingView
import com.music.vivi.ui.screens.wrapped.pages.WrappedPlaylistPage
import com.music.vivi.ui.screens.wrapped.pages.WrappedRecapPage
import com.music.vivi.ui.screens.wrapped.pages.WrappedSpotlightPage
import com.music.vivi.ui.screens.wrapped.pages.WrappedTimePage
import com.music.vivi.ui.screens.wrapped.pages.WrappedTopArtistsPage
import com.music.vivi.ui.screens.wrapped.pages.WrappedTopSongsPage
import com.music.vivi.ui.utils.rememberReducedMotion
import com.music.vivi.ui.utils.resize
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WrappedScreen(
    navController: NavController,
    viewModel: WrappedViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val onClose: () -> Unit = {
        if (state.loadState is WrappedLoadState.Ready) {
            navController.previousBackStackEntry?.savedStateHandle?.set("wrapped_seen", true)
        }
        navController.popBackStack()
    }
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val playerConnection = LocalPlayerConnection.current
    val reducedMotion = rememberReducedMotion()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val audioService = remember(context) { WrappedAudioService(context.applicationContext) }
    val isMuted by audioService.isMuted.collectAsState()

    var isAppPaused by remember { mutableStateOf(false) }
    var isHoldPaused by remember { mutableStateOf(false) }
    var isManuallyPaused by remember { mutableStateOf(false) }
    val isPaused = isAppPaused || isHoldPaused || isManuallyPaused

    DisposableEffect(lifecycleOwner, view, audioService) {
        val window = (view.context as? android.app.Activity)?.window
        val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> isAppPaused = true
                Lifecycle.Event.ON_RESUME -> isAppPaused = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
            lifecycleOwner.lifecycle.removeObserver(observer)
            audioService.release()
        }
    }

    LaunchedEffect(isAppPaused, isManuallyPaused, isMuted) {
        audioService.setPaused(isAppPaused || isManuallyPaused || isMuted)
    }

    val pages = remember(state.topSongs, state.topArtists, state.topAlbums) {
        state.buildPages()
    }
    val pageSchemes = rememberWrappedPageSchemes(state)
    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
    val quip = rememberSaveable(state.totalMinutes) {
        WrappedMessages.forMinutes(state.totalMinutes)
    }
    val playlistErrorMsg = stringResource(R.string.wrapped_playlist_error)

    val currentPage = pagerState.currentPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val settledPage = pagerState.settledPage.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val currentScreen = pages.getOrElse(currentPage) { WrappedPage.Intro }
    val settledScreen = pages.getOrElse(settledPage) { WrappedPage.Intro }
    val activeScheme = pageSchemes.getValue(currentScreen)

    // Only stream/decode preview audio after the user explicitly unmutes.
    LaunchedEffect(pagerState, state.loadState, state.trackMap, pages, isMuted) {
        if (isMuted || state.loadState !is WrappedLoadState.Ready) return@LaunchedEffect
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { index ->
                val page = pages.getOrNull(index) ?: return@collect
                audioService.playTrack(state.trackMap[page])
            }
    }

    val slideSpec: FiniteAnimationSpec<Float> = if (reducedMotion) {
        snap()
    } else {
        MaterialTheme.motionScheme.defaultSpatialSpec()
    }
    val currentSlideSpec by rememberUpdatedState(slideSpec)
    val activeProgress = remember(settledPage, pages.size) { Animatable(0f) }

    val shouldAutoAdvance = state.loadState is WrappedLoadState.Ready && settledScreen.autoAdvances
    val showBottomControls = state.loadState is WrappedLoadState.Ready && currentScreen.autoAdvances

    LaunchedEffect(settledPage, isPaused, shouldAutoAdvance, pages.size) {
        if (!shouldAutoAdvance || isPaused) return@LaunchedEffect
        val remainingMs = ((1f - activeProgress.value) * STORY_DURATION_MS).toInt().coerceAtLeast(1)
        activeProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing),
        )
        if (activeProgress.value >= 1f && settledPage < pages.lastIndex) {
            pagerState.animateScrollToPage(settledPage + 1, animationSpec = currentSlideSpec)
        }
    }

    val openPlaylist: (String) -> Unit = { playlistId ->
        navController.navigate("local_playlist/$playlistId")
    }

    MaterialTheme(colorScheme = activeScheme) {
        WrappedBackground(
            accentColor = MaterialTheme.colorScheme.primary,
            secondaryColor = MaterialTheme.colorScheme.tertiary,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                when (state.loadState) {
                    is WrappedLoadState.Loading -> WrappedLoadingView()
                    is WrappedLoadState.Empty -> WrappedEmptyView(onClose = onClose)
                    is WrappedLoadState.Error -> WrappedErrorView(
                        onRetry = { viewModel.retry() },
                        onClose = onClose,
                    )
                    is WrappedLoadState.Ready -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(pages.size, currentScreen) {
                                    if (!currentScreen.autoAdvances) return@pointerInput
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
                                            val index = pagerState.currentPage
                                            if (offset.x < size.width * 0.28f && index > 0) {
                                                scope.launch {
                                                    pagerState.animateScrollToPage(index - 1, animationSpec = currentSlideSpec)
                                                }
                                            } else if (offset.x > size.width * 0.72f && index < pages.lastIndex) {
                                                scope.launch {
                                                    pagerState.animateScrollToPage(index + 1, animationSpec = currentSlideSpec)
                                                }
                                            }
                                        },
                                    )
                                },
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                beyondViewportPageCount = 1,
                                modifier = Modifier.fillMaxSize(),
                            ) { index ->
                                val page = pages[index]
                                val pageScheme = pageSchemes.getValue(page)
                                val isVisible = currentPage == index

                                MaterialTheme(colorScheme = pageScheme) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                val offset = ((pagerState.currentPage - index) + pagerState.currentPageOffsetFraction)
                                                    .absoluteValue
                                                    .coerceIn(0f, 1f)
                                                val scale = 1f - (offset * 0.04f)
                                                scaleX = scale
                                                scaleY = scale
                                                alpha = 1f - (offset * 0.22f)
                                            },
                                    ) {
                                        when (page) {
                                            WrappedPage.Intro -> WrappedIntroPage(
                                                isVisible = isVisible,
                                                isPaused = isPaused,
                                                onStart = {
                                                    if (pages.lastIndex >= 1) {
                                                        scope.launch {
                                                            pagerState.animateScrollToPage(1, animationSpec = currentSlideSpec)
                                                        }
                                                    }
                                                },
                                            )
                                            WrappedPage.Time -> WrappedTimePage(
                                                state = state,
                                                quip = quip,
                                                isVisible = isVisible,
                                            )
                                            WrappedPage.TopSong -> {
                                                val song = state.topSong
                                                WrappedSpotlightPage(
                                                    eyebrow = stringResource(R.string.wrapped_card_top_song),
                                                    eyebrowIconRes = R.drawable.music_note,
                                                    title = song?.title ?: stringResource(R.string.wrapped_no_data),
                                                    subtitle = song?.artistName,
                                                    durationMs = song?.timeListened ?: 0L,
                                                    playsCount = song?.songCountListened ?: 0,
                                                    imageUrl = song?.thumbnailUrl?.resize(512, 512),
                                                    imageDescription = stringResource(R.string.wrapped_top_song_album_art_content_description),
                                                    artworkShape = RoundedCornerShape(30.dp),
                                                    sealShape = MaterialShapes.Sunny.toShape(),
                                                    fallbackIconRes = R.drawable.music_note,
                                                )
                                            }
                                            WrappedPage.TopSongs -> WrappedTopSongsPage(
                                                songs = state.topSongs,
                                                isVisible = isVisible,
                                            )
                                            WrappedPage.TopArtist -> {
                                                val artist = state.topArtist
                                                WrappedSpotlightPage(
                                                    eyebrow = stringResource(R.string.wrapped_card_top_artist),
                                                    eyebrowIconRes = R.drawable.artist,
                                                    title = artist?.artist?.name ?: stringResource(R.string.wrapped_no_data),
                                                    subtitle = null,
                                                    durationMs = (artist?.timeListened ?: 0).toLong(),
                                                    playsCount = artist?.songCount ?: 0,
                                                    imageUrl = artist?.artist?.thumbnailUrl?.resize(512, 512),
                                                    imageDescription = stringResource(R.string.wrapped_top_artist_image_content_description),
                                                    artworkShape = CircleShape,
                                                    sealShape = MaterialShapes.Clover8Leaf.toShape(),
                                                    fallbackIconRes = R.drawable.person,
                                                )
                                            }
                                            WrappedPage.TopArtists -> WrappedTopArtistsPage(
                                                artists = state.topArtists,
                                                isVisible = isVisible,
                                            )
                                            WrappedPage.TopAlbums -> WrappedAlbumsPage(
                                                albums = state.topAlbums,
                                                isVisible = isVisible,
                                            )
                                            WrappedPage.Playlist -> WrappedPlaylistPage(
                                                playlistState = state.playlistCreationState,
                                                onCreatePlaylist = { coverName ->
                                                    viewModel.createPlaylist(coverName) { result ->
                                                        if (result is PlaylistCreationState.Error) {
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar(playlistErrorMsg)
                                                            }
                                                        }
                                                    }
                                                },
                                                onOpenPlaylist = openPlaylist,
                                            )
                                            WrappedPage.Recap -> WrappedRecapPage(
                                                state = state,
                                                onOpenPlaylist = openPlaylist,
                                                onShareError = { msg ->
                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                },
                                                onClose = onClose,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Top story chrome
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .safeDrawingPadding()
                        .padding(horizontal = WrappedSpacing.Md, vertical = 12.dp),
                ) {
                    if (state.loadState is WrappedLoadState.Ready) {
                        StoryProgressBar(
                            totalSteps = pages.size,
                            currentStep = currentPage,
                            progressProvider = {
                                when {
                                    currentPage != settledPage -> 0f
                                    shouldAutoAdvance -> activeProgress.value
                                    else -> 1f
                                }
                            },
                            isPaused = isPaused,
                            reducedMotion = reducedMotion,
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.84f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        ) {
                            val badgeText = if (state.loadState is WrappedLoadState.Ready) {
                                "${WrappedConstants.YEAR} \u2022 ${currentPage + 1}/${pages.size}"
                            } else {
                                "${WrappedConstants.YEAR} Wrapped"
                            }
                            Text(
                                text = badgeText,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(WrappedSpacing.Sm)) {
                            if (state.loadState is WrappedLoadState.Ready) {
                                FilledTonalIconButton(
                                    onClick = {
                                        val nextMuted = audioService.toggleMute()
                                        if (!nextMuted) {
                                            playerConnection?.player?.pause()
                                        }
                                    },
                                    shapes = IconButtonDefaults.shapes(),
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.84f),
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(if (isMuted) R.drawable.volume_off else R.drawable.volume_up),
                                        contentDescription = stringResource(if (isMuted) R.string.unmute else R.string.mute),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }

                            FilledTonalIconButton(
                                onClick = onClose,
                                shapes = IconButtonDefaults.shapes(),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.84f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.close),
                                    contentDescription = stringResource(R.string.close),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }

                // Bottom floating story controls on auto-advancing slides
                AnimatedVisibility(
                    visible = showBottomControls,
                    enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                        slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it / 2 },
                    exit = fadeOut(tween(160)) + slideOutVertically(tween(160)) { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .safeDrawingPadding()
                        .padding(bottom = 16.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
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
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_nav_chevron_left),
                                    contentDescription = stringResource(R.string.previous),
                                    modifier = Modifier.size(22.dp),
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { isManuallyPaused = !isManuallyPaused },
                                shapes = IconButtonDefaults.shapes(),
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
                                    },
                                ),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    painter = painterResource(if (isPaused) R.drawable.play else R.drawable.pause),
                                    contentDescription = stringResource(if (isPaused) R.string.play else R.string.pause),
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (currentPage < pages.lastIndex) {
                                        scope.launch {
                                            pagerState.animateScrollToPage(currentPage + 1, animationSpec = currentSlideSpec)
                                        }
                                    }
                                },
                                enabled = currentPage < pages.lastIndex,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_nav_chevron_right),
                                    contentDescription = stringResource(R.string.next),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .safeDrawingPadding()
                        .padding(bottom = 76.dp, start = 16.dp, end = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun StoryProgressBar(
    totalSteps: Int,
    currentStep: Int,
    progressProvider: () -> Float,
    isPaused: Boolean,
    reducedMotion: Boolean,
) {
    val heightSpec: FiniteAnimationSpec<Dp> = if (reducedMotion) {
        snap()
    } else {
        tween(durationMillis = 180, easing = FastOutSlowInEasing)
    }
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
    val completedColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f)
    val activeColor = MaterialTheme.colorScheme.primary.copy(alpha = if (isPaused) 0.55f else 1f)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(WrappedSpacing.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until totalSteps) {
            val isActive = index == currentStep
            val segmentHeight by animateDpAsState(
                targetValue = if (isActive) 5.dp else 3.dp,
                animationSpec = heightSpec,
                label = "wrappedProgressHeight",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(segmentHeight)
                    .clip(CircleShape)
                    .background(trackColor),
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
                        .background(if (isActive) activeColor else completedColor),
                )
            }
        }
    }
}

private const val STORY_DURATION_MS = 5_000f
