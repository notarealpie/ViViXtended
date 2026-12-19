/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.search

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.ViewModelStoreOwner
import androidx.activity.compose.LocalActivity
import coil3.compose.SubcomposeAsyncImage
import coil3.request.ImageRequest
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.vivi.models.toMediaMetadata
import com.music.vivi.ui.component.LocalMenuState
import com.music.vivi.ui.component.NavigationTitle
import com.music.vivi.ui.component.YouTubeGridItem
import com.music.vivi.ui.menu.YouTubeAlbumMenu
import com.music.vivi.ui.menu.YouTubePlaylistMenu
import com.music.vivi.ui.utils.resize
import com.music.vivi.utils.listItemShape
import com.music.vivi.viewmodels.ChartsViewModel
import com.music.vivi.viewmodels.NewReleaseViewModel
import kotlinx.coroutines.launch
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.utils.YouTubeUrlParser
import com.music.vivi.LocalDatabase
import com.music.vivi.LocalIsPlayerExpanded
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.constants.PauseSearchHistoryKey
import com.music.vivi.constants.SearchSource
import com.music.vivi.db.entities.SearchHistory
import com.music.vivi.playback.queues.YouTubeQueue
import com.music.vivi.ui.component.ExpressiveBox
import com.music.vivi.ui.theme.LocalPureBlack
import com.music.vivi.ui.utils.rememberReducedMotion
import com.music.vivi.utils.rememberPreference
import kotlinx.coroutines.delay
import java.net.URLEncoder

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchScreen(
    navController: NavController,
    pureBlack: Boolean,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptic = LocalHapticFeedback.current
    val isPlayerExpanded = LocalIsPlayerExpanded.current
    val playerConnection = LocalPlayerConnection.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val reducedMotion = rememberReducedMotion()

    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    val pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, defaultValue = false)

    var searchActive by rememberSaveable { mutableStateOf(false) }
    var isNavigatingToResults by remember { mutableStateOf(false) }
    var lastSubmittedQuery by remember { mutableStateOf("") }
    var lastSubmittedAtMs by remember { mutableLongStateOf(0L) }
    var pendingSubmittedQuery by remember { mutableStateOf<String?>(null) }

    var showVoiceSheet by remember { mutableStateOf(false) }
    var voiceTranscript by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var voiceAttempt by remember { mutableIntStateOf(0) }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(searchActive) {
        if (!searchActive) {
            keyboardController?.hide()
            runCatching { focusManager.clearFocus() }
        }
    }

    val collapseSearch: (Boolean) -> Unit = remember(keyboardController, focusManager) {
        { clearQuery ->
            searchActive = false
            if (clearQuery) {
                query = TextFieldValue("")
            }
            keyboardController?.hide()
            runCatching { focusManager.clearFocus() }
        }
    }

    BackHandler(enabled = searchActive) {
        collapseSearch(false)
    }

    LaunchedEffect(pendingSubmittedQuery) {
        val searchQuery = pendingSubmittedQuery ?: return@LaunchedEffect
        pendingSubmittedQuery = null

        keyboardController?.hide()
        runCatching { focusManager.clearFocus() }
        kotlinx.coroutines.yield()

        when (val parsedUrl = runCatching { YouTubeUrlParser.parse(searchQuery) }.getOrNull()) {
            is YouTubeUrlParser.ParsedUrl.Video -> {
                playerConnection?.playQueue(
                    YouTubeQueue(
                        WatchEndpoint(videoId = parsedUrl.id),
                    ),
                )
            }

            is YouTubeUrlParser.ParsedUrl.Artist -> {
                navController.navigate("artist/${parsedUrl.id}")
            }

            null -> {
                navController.navigate("search/${URLEncoder.encode(searchQuery, "UTF-8")}")
            }
        }

        delay(450L)
        isNavigatingToResults = false
    }

    val submitSearch: (String) -> Unit = remember(pauseSearchHistory) {
        { rawQuery ->
            val searchQuery = rawQuery.trim()
            val now = SystemClock.uptimeMillis()
            val isDuplicateSubmit =
                searchQuery == lastSubmittedQuery && (now - lastSubmittedAtMs) < 400L

            if (searchQuery.isNotEmpty() && !isDuplicateSubmit) {
                lastSubmittedQuery = searchQuery
                lastSubmittedAtMs = now
                isNavigatingToResults = true
                searchActive = false
                query = TextFieldValue("")
                keyboardController?.hide()

                if (!pauseSearchHistory) {
                    database.query {
                        insert(SearchHistory(query = searchQuery))
                    }
                }

                pendingSubmittedQuery = searchQuery
            }
        }
    }

    val beginVoiceListening: () -> Unit = {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            voiceTranscript = ""
            voiceError = null
            isListening = true
            voiceAttempt++
            showVoiceSheet = true
        } else {
            Toast.makeText(context, R.string.voice_search_not_available, Toast.LENGTH_SHORT).show()
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginVoiceListening()
        } else {
            Toast.makeText(context, R.string.voice_search_permission_denied, Toast.LENGTH_SHORT).show()
        }
    }

    val triggerVoiceSearch: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            beginVoiceListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val surfaceBg = if (pureBlack) Color.Black else MaterialTheme.colorScheme.background
    val searchBarColor = if (pureBlack) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val playerAwarePadding = LocalPlayerAwareWindowInsets.current.asPaddingValues()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaceBg),
    ) {
        // Collapsed Browse View (M3E Search Capsule + Mood & Genres Grid)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // Expressive Search Capsule + Connected Voice Search Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = searchBarColor,
                    onClick = {
                        if (!isNavigatingToResults) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            searchActive = true
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 18.dp, end = 12.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.search),
                            contentDescription = stringResource(R.string.search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (query.text.isEmpty()) {
                                DynamicSearchPlaceholder(
                                    searchSource = SearchSource.ONLINE,
                                    style = TextStyle(
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 16.sp,
                                    ),
                                )
                            } else {
                                Text(
                                    text = query.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (query.text.isNotEmpty()) {
                            IconButton(
                                onClick = { query = TextFieldValue("") },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.close),
                                    contentDescription = stringResource(R.string.detail_clear_search),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = triggerVoiceSearch,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.mic),
                            contentDescription = stringResource(R.string.voice_search),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            val activity = LocalActivity.current
            val owner = activity as? ViewModelStoreOwner
            val chartsViewModel: ChartsViewModel = if (owner != null) {
                hiltViewModel(viewModelStoreOwner = owner)
            } else {
                hiltViewModel()
            }
            val newReleaseViewModel: NewReleaseViewModel = if (owner != null) {
                hiltViewModel(viewModelStoreOwner = owner)
            } else {
                hiltViewModel()
            }
            val chartsPage by chartsViewModel.chartsPage.collectAsState()
            val isChartsLoading by chartsViewModel.isLoading.collectAsState()
            val chartsError by chartsViewModel.error.collectAsState()
            val newReleaseAlbums by newReleaseViewModel.newReleaseAlbums.collectAsState()
            val coroutineScope = rememberCoroutineScope()
            val menuState = LocalMenuState.current
            val isPlaying by playerConnection?.isPlaying?.collectAsState() ?: remember { mutableStateOf(false) }
            val mediaMetadata by playerConnection?.mediaMetadata?.collectAsState() ?: remember { mutableStateOf(null) }
            val distinctNewReleases = remember(newReleaseAlbums) { newReleaseAlbums.distinctBy { it.id } }
            val chartSongSection = remember(chartsPage) {
                chartsPage?.sections?.firstOrNull { section -> section.items.any { it is SongItem } }
            }
            val chartSongs = remember(chartSongSection) {
                chartSongSection?.items?.filterIsInstance<SongItem>().orEmpty()
            }
            val thumbSizePx = with(LocalDensity.current) { 56.dp.roundToPx() }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    bottom = playerAwarePadding.calculateBottomPadding() + 12.dp,
                ),
            ) {
                if (isChartsLoading && chartsPage == null) {
                    item(key = "suggestions_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 100.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            LoadingIndicator()
                        }
                    }
                } else if (chartsPage != null) {
                    if (chartSongs.isNotEmpty()) {
                        item(key = "suggestions_songs_pager") {
                            val pages = remember(chartSongs) { chartSongs.chunked(5) }
                            val pagerState = rememberPagerState(pageCount = { pages.size })
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.suggestions),
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 12.dp, start = 4.dp),
                                )
                                HorizontalPager(
                                    state = pagerState,
                                    pageSpacing = 12.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) { pageIndex ->
                                    val pageSongs = pages[pageIndex]
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        pageSongs.forEachIndexed { localIndex, song ->
                                            val globalIndex = pageIndex * 5 + localIndex
                                            val shape = listItemShape(localIndex, pageSongs.size)
                                            val imageRequest = remember(song.thumbnail, thumbSizePx) {
                                                ImageRequest.Builder(context)
                                                    .data(song.thumbnail.resize(544, 544))
                                                    .size(thumbSizePx)
                                                    .build()
                                            }
                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = shape,
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                            ) {
                                                ListItem(
                                                    modifier = Modifier.clickable {
                                                        playerConnection?.playQueue(
                                                            YouTubeQueue.radio(song.toMediaMetadata())
                                                        )
                                                    },
                                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                                    overlineContent = {
                                                        Text(
                                                            text = "#${globalIndex + 1}",
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.Bold,
                                                        )
                                                    },
                                                    headlineContent = {
                                                        Text(
                                                            text = song.title,
                                                            maxLines = 1,
                                                            modifier = Modifier.basicMarquee(),
                                                        )
                                                    },
                                                    supportingContent = {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            if (song.explicit) {
                                                                Icon(
                                                                    painter = painterResource(R.drawable.explicit),
                                                                    contentDescription = null,
                                                                    modifier = Modifier
                                                                        .size(16.dp)
                                                                        .padding(end = 4.dp),
                                                                )
                                                            }
                                                            Text(
                                                                text = song.artists.joinToString { it.name },
                                                                maxLines = 1,
                                                                modifier = Modifier.basicMarquee(),
                                                            )
                                                        }
                                                    },
                                                    trailingContent = {
                                                        SubcomposeAsyncImage(
                                                            model = imageRequest,
                                                            contentDescription = song.title,
                                                            contentScale = ContentScale.Crop,
                                                            loading = {
                                                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                                    LoadingIndicator()
                                                                }
                                                            },
                                                            modifier = Modifier
                                                                .size(56.dp)
                                                                .clip(RoundedCornerShape(6.dp)),
                                                        )
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }

                                if (pagerState.pageCount > 1) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Surface(
                                                onClick = {
                                                    coroutineScope.launch {
                                                        pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                                    }
                                                },
                                                enabled = pagerState.currentPage > 0,
                                                shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp, topEnd = 4.dp, bottomEnd = 4.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                contentColor = if (pagerState.currentPage > 0) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                                },
                                                modifier = Modifier.size(48.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(painterResource(R.drawable.chevron_leftpx), contentDescription = null)
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .defaultMinSize(minWidth = 88.dp),
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 16.dp),
                                                ) {
                                                    Text(
                                                        text = stringResource(
                                                            R.string.page_indicator,
                                                            pagerState.currentPage + 1,
                                                            pagerState.pageCount,
                                                        ),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                }
                                            }
                                            Surface(
                                                onClick = {
                                                    coroutineScope.launch {
                                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                                    }
                                                },
                                                enabled = pagerState.currentPage < pagerState.pageCount - 1,
                                                shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                                contentColor = if (pagerState.currentPage < pagerState.pageCount - 1) {
                                                    MaterialTheme.colorScheme.onSurface
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                                },
                                                modifier = Modifier.size(48.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(painterResource(R.drawable.chevron_right_px), contentDescription = null)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (distinctNewReleases.isNotEmpty()) {
                        item(key = "new_releases_title") {
                            NavigationTitle(
                                title = stringResource(R.string.new_release_channel_name),
                                onClick = { navController.navigate("new_release") },
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        item(key = "new_releases_row") {
                            LazyRow(
                                contentPadding = WindowInsets.systemBars
                                    .only(WindowInsetsSides.Horizontal)
                                    .asPaddingValues(),
                            ) {
                                items(
                                    items = distinctNewReleases,
                                    key = { it.id },
                                ) { album ->
                                    YouTubeGridItem(
                                        item = album,
                                        isActive = mediaMetadata?.album?.id == album.id,
                                        isPlaying = isPlaying,
                                        coroutineScope = coroutineScope,
                                        modifier = Modifier.combinedClickable(
                                            onClick = { navController.navigate("album/${album.id}") },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                menuState.show {
                                                    YouTubeAlbumMenu(
                                                        albumItem = album,
                                                        navController = navController,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    chartsPage?.sections.orEmpty().forEachIndexed { sectionIndex, section ->
                        val playlists = section.items.filterIsInstance<PlaylistItem>().distinctBy { it.id }
                        if (playlists.isNotEmpty()) {
                            item(key = "chart_playlists_title_$sectionIndex") {
                                NavigationTitle(
                                    title = section.title,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                            item(key = "chart_playlists_row_$sectionIndex") {
                                LazyRow(
                                    contentPadding = WindowInsets.systemBars
                                        .only(WindowInsetsSides.Horizontal)
                                        .asPaddingValues(),
                                ) {
                                    items(
                                        items = playlists,
                                        key = { it.id },
                                    ) { playlist ->
                                        YouTubeGridItem(
                                            item = playlist,
                                            isActive = false,
                                            isPlaying = isPlaying,
                                            coroutineScope = coroutineScope,
                                            modifier = Modifier.combinedClickable(
                                                onClick = { navController.navigate("online_playlist/${playlist.id}") },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        YouTubePlaylistMenu(
                                                            playlist = playlist,
                                                            coroutineScope = coroutineScope,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (!isChartsLoading) {
                    item(key = "suggestions_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 100.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = chartsError ?: stringResource(R.string.error_unknown),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                OutlinedButton(onClick = { chartsViewModel.loadCharts() }) {
                                    Text(stringResource(R.string.retry))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Expanded Full-Screen M3E Search View (top-anchored spatial open + deferred IME focus)
        AnimatedVisibility(
            visible = searchActive,
            enter = if (reducedMotion) {
                fadeIn()
            } else {
                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                    slideInVertically(
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    ) { -it / 24 } +
                    scaleIn(
                        initialScale = 0.94f,
                        transformOrigin = TransformOrigin(0.5f, 0f),
                        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    )
            },
            exit = if (reducedMotion) {
                fadeOut()
            } else {
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                    slideOutVertically(
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    ) { -it / 24 } +
                    scaleOut(
                        targetScale = 0.95f,
                        transformOrigin = TransformOrigin(0.5f, 0f),
                        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    )
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            LaunchedEffect(searchActive, isPlayerExpanded) {
                if (searchActive && !isPlayerExpanded) {
                    if (!reducedMotion) {
                        delay(120L)
                    } else {
                        kotlinx.coroutines.yield()
                    }
                    runCatching { focusRequester.requestFocus() }
                    keyboardController?.show()
                }
            }
            Surface(
                color = surfaceBg,
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .imePadding(),
                ) {
                    // Docked M3E Expanded Input Bar
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = searchBarColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .height(56.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp),
                        ) {
                            IconButton(
                                onClick = { collapseSearch(true) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.arrow_back),
                                    contentDescription = stringResource(R.string.dismiss),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (query.text.isEmpty()) {
                                    DynamicSearchPlaceholder(
                                        searchSource = SearchSource.ONLINE,
                                        style = TextStyle(
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 16.sp,
                                        ),
                                    )
                                }
                                BasicTextField(
                                    value = query,
                                    onValueChange = { newValue -> query = newValue },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = { submitSearch(query.text) },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester),
                                )
                            }

                            if (query.text.isNotEmpty()) {
                                IconButton(
                                    onClick = { query = TextFieldValue("") },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.close),
                                        contentDescription = stringResource(R.string.detail_clear_search),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = triggerVoiceSearch,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.mic),
                                        contentDescription = stringResource(R.string.voice_search),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    )

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        OnlineSearchScreen(
                            query = query.text,
                            onQueryChange = { newValue -> query = newValue },
                            navController = navController,
                            onSearch = { submitSearch(it) },
                            onDismiss = { collapseSearch(false) },
                            pureBlack = pureBlack,
                        )
                    }
                }
            }
        }
    }

    if (showVoiceSheet) {
        DisposableEffect(voiceAttempt) {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                    voiceError = null
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    isListening = false
                }
                override fun onError(error: Int) {
                    isListening = false
                    voiceError = context.getString(R.string.voice_search_no_match)
                }
                override fun onResults(results: Bundle?) {
                    isListening = false
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull { it.isNotBlank() }
                    if (!spoken.isNullOrBlank()) {
                        showVoiceSheet = false
                        submitSearch(spoken)
                    } else {
                        voiceError = context.getString(R.string.voice_search_no_match)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull { it.isNotBlank() }
                    if (!partial.isNullOrBlank()) {
                        voiceTranscript = partial
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            recognizer.startListening(intent)
            onDispose {
                recognizer.destroy()
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showVoiceSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = if (LocalPureBlack.current) Color.Black else MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(MaterialShapes.Cookie9Sided.toShape())
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.mic),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.voice_search),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = voiceError ?: voiceTranscript.ifBlank { stringResource(R.string.voice_search_listening) },
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (isListening) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                        strokeCap = StrokeCap.Round,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OutlinedButton(onClick = { showVoiceSheet = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                    if (!isListening) {
                        Button(onClick = {
                            voiceTranscript = ""
                            voiceError = null
                            isListening = true
                            voiceAttempt++
                        }) {
                            Text(stringResource(R.string.voice_search_try_again))
                        }
                    }
                }
            }
        }
    }

    // Manage keyboard cleanly across lifecycle and player expansion
    DisposableEffect(lifecycleOwner, isPlayerExpanded) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isNavigatingToResults = false
                    if (isPlayerExpanded) {
                        keyboardController?.hide()
                        runCatching { focusManager.clearFocus() }
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    keyboardController?.hide()
                    runCatching { focusManager.clearFocus() }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        if (isPlayerExpanded) {
            keyboardController?.hide()
            runCatching { focusManager.clearFocus() }
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}
