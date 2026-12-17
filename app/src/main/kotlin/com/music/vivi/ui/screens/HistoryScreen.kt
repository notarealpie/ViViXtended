/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachReversed
import androidx.compose.ui.util.lerp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation.NavController
import com.music.innertube.utils.parseCookieString
import com.music.vivi.LocalPlayerAwareWindowInsets
import com.music.vivi.LocalPlayerConnection
import com.music.vivi.R
import com.music.vivi.constants.HistorySource
import com.music.vivi.constants.InnerTubeCookieKey
import com.music.vivi.db.entities.EventWithSong
import com.music.vivi.extensions.metadata
import com.music.vivi.extensions.toMediaItem
import com.music.vivi.models.toMediaMetadata
import com.music.vivi.playback.PlayerConnection
import com.music.vivi.playback.queues.ListQueue
import com.music.vivi.playback.queues.YouTubeQueue
import com.music.vivi.ui.component.HideOnScrollFAB
import com.music.vivi.ui.component.IconButton as LongClickableIconButton
import com.music.vivi.ui.component.LocalMenuState
import com.music.vivi.ui.component.NavigationTitle
import com.music.vivi.ui.component.SongListItem
import com.music.vivi.ui.component.YouTubeListItem
import com.music.vivi.ui.menu.SelectionMediaMetadataMenu
import com.music.vivi.ui.menu.SongMenu
import com.music.vivi.ui.menu.YouTubeSongMenu
import com.music.vivi.ui.utils.backToMain
import com.music.vivi.utils.listItemShape
import com.music.vivi.utils.rememberPreference
import com.music.vivi.viewmodels.DateAgo
import com.music.vivi.viewmodels.FlatHistoryItem
import com.music.vivi.viewmodels.ForceSyncState
import com.music.vivi.viewmodels.HistoryViewModel
import java.time.format.DateTimeFormatter

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class,
)
@Composable
fun HistoryScreen(
    navController: NavController,
    viewModel: HistoryViewModel = (LocalActivity.current as? ViewModelStoreOwner)?.let { hiltViewModel(it) } ?: hiltViewModel(),
) {
    val context = LocalContext.current
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

    var inSelectMode by rememberSaveable { mutableStateOf(false) }
    val selection = rememberSaveable(
        saver = listSaver<MutableList<Long>, Long>(
            save = { it.toList() },
            restore = { it.toMutableStateList() },
        )
    ) { mutableStateListOf() }
    val onExitSelectionMode = {
        inSelectMode = false
        selection.clear()
    }

    var isSearching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue())
    }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isSearching, inSelectMode) {
        if (isSearching && !inSelectMode) {
            kotlinx.coroutines.yield()
            runCatching { focusRequester.requestFocus() }
        }
    }
    if (isSearching) {
        BackHandler {
            isSearching = false
            query = TextFieldValue()
        }
    } else if (inSelectMode) {
        BackHandler(onBack = onExitSelectionMode)
    }

    val historySource by viewModel.historySource.collectAsState()
    val flatLocalItems by viewModel.flatLocalItems.collectAsState()
    val flatRemoteItems by viewModel.flatRemoteItems.collectAsState()
    val allEvents by viewModel.filteredFlatEvents.collectAsState()
    val isRefreshingRemote by viewModel.isRefreshingRemote.collectAsState()
    val pendingOfflineCount by viewModel.pendingOfflineCount.collectAsState()
    val forceSyncState by viewModel.forceSyncState.collectAsState()

    LaunchedEffect(query.text) {
        viewModel.searchQuery.value = query.text
    }

    val innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
    val isLoggedIn = remember(innerTubeCookie) {
        "SAPISID" in parseCookieString(innerTubeCookie)
    }
    val keyboardController = LocalSoftwareKeyboardController.current

    fun dateAgoToString(dateAgo: DateAgo): String = when (dateAgo) {
        DateAgo.Today -> context.getString(R.string.today)
        DateAgo.Yesterday -> context.getString(R.string.yesterday)
        DateAgo.ThisWeek -> context.getString(R.string.this_week)
        DateAgo.LastWeek -> context.getString(R.string.last_week)
        is DateAgo.Other -> dateAgo.date.format(DateTimeFormatter.ofPattern("yyyy/MM"))
    }

    LaunchedEffect(allEvents) {
        selection.fastForEachReversed { eventId ->
            if (allEvents.find { it.event.id == eventId } == null) {
                selection.remove(eventId)
            }
        }
    }

    LaunchedEffect(playerConnection) {
        viewModel.bindPlayerConnection(playerConnection)
    }

    val lazyListState = rememberLazyListState()

    val switchSource: (HistorySource) -> Unit = { target ->
        viewModel.historySource.value = target
        if (target == HistorySource.REMOTE && isLoggedIn && viewModel.historyPage.value == null) {
            viewModel.fetchRemoteHistory()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HistoryPullRefreshContainer(
            pullRefreshEnabled = historySource == HistorySource.REMOTE && isLoggedIn,
            isRefreshing = isRefreshingRemote,
            onRefresh = viewModel::fetchRemoteHistory,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Top))
                .clipToBounds(),
        ) {
            HistoryFeedContent(
                lazyListState = lazyListState,
                historySource = historySource,
                isLoggedIn = isLoggedIn,
                isRefreshingRemote = isRefreshingRemote,
                queryText = query.text,
                pendingOfflineCount = pendingOfflineCount,
                forceSyncState = forceSyncState,
                flatLocalItems = flatLocalItems,
                flatRemoteItems = flatRemoteItems,
                inSelectMode = inSelectMode,
                selection = selection,
                mediaMetadataId = mediaMetadata?.id,
                isPlaying = isPlaying,
                dateAgoToString = ::dateAgoToString,
                onSelectSource = switchSource,
                onForceSync = viewModel::forceSyncMissingHistory,
                onCheckedChange = { eventId, checked ->
                    if (checked) {
                        if (eventId !in selection) selection.add(eventId)
                    } else {
                        selection.remove(eventId)
                    }
                },
                onEnterSelectMode = { eventId ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    inSelectMode = true
                    if (eventId !in selection) selection.add(eventId)
                },
                onShowLocalSongMenu = { event ->
                    menuState.show {
                        SongMenu(
                            originalSong = event.song,
                            event = event.event,
                            navController = navController,
                            onDismiss = menuState::dismiss,
                        )
                    }
                },
                onShowRemoteSongMenu = { song ->
                    menuState.show {
                        YouTubeSongMenu(
                            song = song,
                            navController = navController,
                            onDismiss = menuState::dismiss,
                            onHistoryRemoved = viewModel::fetchRemoteHistory,
                        )
                    }
                },
                playerConnection = playerConnection,
            )
        }

        val fabVisible = if (historySource == HistorySource.REMOTE) {
            isLoggedIn && flatRemoteItems.any { it is FlatHistoryItem.RemoteSong }
        } else {
            allEvents.isNotEmpty()
        }
        HideOnScrollFAB(
            visible = fabVisible && !inSelectMode,
            lazyListState = lazyListState,
            icon = R.drawable.shuffle,
            onClick = {
                if (historySource == HistorySource.REMOTE) {
                    val songs = flatRemoteItems.filterIsInstance<FlatHistoryItem.RemoteSong>()
                    if (songs.isNotEmpty()) {
                        playerConnection.playQueue(
                            ListQueue(
                                title = context.getString(R.string.history),
                                items = songs.map { it.song.toMediaItem() }.shuffled(),
                            )
                        )
                    }
                } else {
                    playerConnection.playQueue(
                        ListQueue(
                            title = context.getString(R.string.history),
                            items = allEvents.map { it.song.toMediaItem() }.shuffled(),
                        )
                    )
                }
            },
        )

        TopAppBar(
            title = {
                val topBarFadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                AnimatedContent(
                    targetState = when {
                        inSelectMode -> HistoryBarMode.SELECTION
                        isSearching -> HistoryBarMode.SEARCH
                        else -> HistoryBarMode.TITLE
                    },
                    transitionSpec = {
                        fadeIn(animationSpec = topBarFadeSpec) togetherWith
                            fadeOut(animationSpec = topBarFadeSpec)
                    },
                    label = "history_topbar_mode",
                ) { mode ->
                    when (mode) {
                        HistoryBarMode.SELECTION -> {
                            Text(
                                text = pluralStringResource(
                                    R.plurals.n_selected,
                                    selection.size,
                                    selection.size,
                                ),
                                style = MaterialTheme.typography.titleLargeEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        HistoryBarMode.SEARCH -> {
                            HistorySearchPill(
                                query = query,
                                onQueryChange = { query = it },
                                onClear = { query = TextFieldValue() },
                                onSearchIme = { keyboardController?.hide() },
                                focusRequester = focusRequester,
                            )
                        }
                        HistoryBarMode.TITLE -> {
                            Text(
                                text = stringResource(R.string.history),
                                style = MaterialTheme.typography.titleLargeEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            },
            navigationIcon = {
                if (inSelectMode) {
                    IconButton(onClick = onExitSelectionMode) {
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = null,
                        )
                    }
                } else {
                    LongClickableIconButton(
                        onClick = {
                            if (isSearching) {
                                isSearching = false
                                query = TextFieldValue()
                            } else {
                                navController.navigateUp()
                            }
                        },
                        onLongClick = {
                            if (!isSearching) {
                                navController.backToMain()
                            }
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back),
                            contentDescription = null,
                        )
                    }
                }
            },
            actions = {
                if (inSelectMode) {
                    Checkbox(
                        checked = selection.size == allEvents.size && selection.isNotEmpty(),
                        onCheckedChange = {
                            if (selection.size == allEvents.size) {
                                selection.clear()
                            } else {
                                selection.clear()
                                selection.addAll(allEvents.map { it.event.id })
                            }
                        },
                    )
                    IconButton(
                        enabled = selection.isNotEmpty(),
                        onClick = {
                            menuState.show {
                                SelectionMediaMetadataMenu(
                                    songSelection = selection.mapNotNull { eventId ->
                                        allEvents.find { it.event.id == eventId }?.song?.toMediaItem()?.metadata
                                    },
                                    onDismiss = menuState::dismiss,
                                    clearAction = onExitSelectionMode,
                                    currentItems = emptyList(),
                                )
                            }
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.more_vert),
                            contentDescription = null,
                        )
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        if (!isSearching && isLoggedIn) {
                            val activeOrQueued =
                                forceSyncState is ForceSyncState.Syncing || pendingOfflineCount > 0
                            FilledTonalIconButton(
                                enabled = forceSyncState !is ForceSyncState.Syncing,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.forceSyncMissingHistory()
                                },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = if (activeOrQueued) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (activeOrQueued) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                ),
                            ) {
                                if (forceSyncState is ForceSyncState.Syncing) {
                                    LoadingIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(R.drawable.cloud_sync),
                                        contentDescription = stringResource(R.string.history_force_sync),
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                        FilledTonalIconButton(
                            onClick = {
                                if (isSearching) {
                                    isSearching = false
                                    query = TextFieldValue()
                                } else {
                                    isSearching = true
                                }
                            },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (isSearching) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (isSearching) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            ),
                        ) {
                            Icon(
                                painter = painterResource(if (isSearching) R.drawable.close else R.drawable.search),
                                contentDescription = stringResource(R.string.history_search_hint),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        )
    }
}

private enum class HistoryBarMode { TITLE, SEARCH, SELECTION }

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun HistoryPullRefreshContainer(
    pullRefreshEnabled: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    if (!pullRefreshEnabled) {
        Box(modifier = modifier, content = content)
        return
    }
    val pullRefreshState = rememberPullToRefreshState()
    val pullDensity = LocalDensity.current
    val indicatorHeightPx = with(pullDensity) { 56.dp.toPx() }
    val topInsetPx = with(pullDensity) { 16.dp.toPx() }
    val animatedPullFraction by animateFloatAsState(
        targetValue = if (isRefreshing) 1f else pullRefreshState.distanceFraction.coerceIn(0f, 1f),
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "history_pull_fraction",
    )
    PullToRefreshBox(
        state = pullRefreshState,
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        indicator = {
            if (animatedPullFraction > 0.001f) {
                val yOffset = lerp(-indicatorHeightPx, topInsetPx, animatedPullFraction)
                if (isRefreshing) {
                    ContainedLoadingIndicator(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset { IntOffset(0, yOffset.toInt()) },
                    )
                } else {
                    ContainedLoadingIndicator(
                        progress = { pullRefreshState.distanceFraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset { IntOffset(0, yOffset.toInt()) },
                    )
                }
            }
        },
        content = content,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
@Composable
private fun HistoryFeedContent(
    lazyListState: LazyListState,
    historySource: HistorySource,
    isLoggedIn: Boolean,
    isRefreshingRemote: Boolean,
    queryText: String,
    pendingOfflineCount: Int,
    forceSyncState: ForceSyncState,
    flatLocalItems: List<FlatHistoryItem>,
    flatRemoteItems: List<FlatHistoryItem>,
    inSelectMode: Boolean,
    selection: List<Long>,
    mediaMetadataId: String?,
    isPlaying: Boolean,
    dateAgoToString: (DateAgo) -> String,
    onSelectSource: (HistorySource) -> Unit,
    onForceSync: () -> Unit,
    onCheckedChange: (Long, Boolean) -> Unit,
    onEnterSelectMode: (Long) -> Unit,
    onShowLocalSongMenu: (EventWithSong) -> Unit,
    onShowRemoteSongMenu: (com.music.innertube.models.SongItem) -> Unit,
    playerConnection: PlayerConnection,
) {
    LazyColumn(
        state = lazyListState,
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = LocalPlayerAwareWindowInsets.current
            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            .asPaddingValues(),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (!inSelectMode) {
            item(key = "history_expressive_controls", contentType = "controls") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    HistorySourceSwitcher(
                        selectedSource = historySource,
                        onSourceSelected = onSelectSource,
                    )
                    HistorySyncCard(
                        isLoggedIn = isLoggedIn,
                        pendingOfflineCount = pendingOfflineCount,
                        forceSyncState = forceSyncState,
                        onForceSync = onForceSync,
                    )
                }
            }
        }

        if (historySource == HistorySource.REMOTE) {
            when {
                !isLoggedIn -> {
                    item(key = "remote_signed_out", contentType = "empty") {
                        HistoryEmptyStateCard(
                            iconRes = R.drawable.person,
                            badgeShape = MaterialShapes.Cookie7Sided.toShape(),
                            title = stringResource(R.string.history_youtube_music),
                            description = stringResource(R.string.history_signed_out_desc),
                            actionLabel = stringResource(R.string.local_history),
                            actionIconRes = R.drawable.phone_android,
                            onAction = { onSelectSource(HistorySource.LOCAL) },
                        )
                    }
                }
                isRefreshingRemote && flatRemoteItems.isEmpty() -> {
                    item(key = "remote_loading", contentType = "loading") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 56.dp),
                        ) {
                            ContainedLoadingIndicator()
                        }
                    }
                }
                flatRemoteItems.isEmpty() -> {
                    item(key = "remote_empty", contentType = "empty") {
                        val isFilteredEmpty = queryText.isNotEmpty()
                        HistoryEmptyStateCard(
                            iconRes = if (isFilteredEmpty) R.drawable.search_off else R.drawable.music_history,
                            badgeShape = if (isFilteredEmpty) {
                                MaterialShapes.Cookie4Sided.toShape()
                            } else {
                                MaterialShapes.Cookie7Sided.toShape()
                            },
                            title = stringResource(
                                if (isFilteredEmpty) R.string.no_results_found else R.string.history_empty_remote_title
                            ),
                            description = if (isFilteredEmpty) "" else stringResource(R.string.history_empty_remote_desc),
                            actionLabel = if (!isFilteredEmpty) stringResource(R.string.history_force_sync) else null,
                            actionIconRes = R.drawable.cloud_sync,
                            onAction = onForceSync,
                        )
                    }
                }
                else -> {
                    items(
                        items = flatRemoteItems,
                        key = { item ->
                            when (item) {
                                is FlatHistoryItem.RemoteHeader -> "remote_header_${item.sectionIndex}_${item.title}"
                                is FlatHistoryItem.RemoteSong -> "remote_${item.sectionIndex}_${item.song.id}_${item.index}"
                                else -> item.hashCode()
                            }
                        },
                        contentType = { item ->
                            when (item) {
                                is FlatHistoryItem.RemoteHeader -> "header"
                                is FlatHistoryItem.RemoteSong -> "remote_song"
                                else -> "unknown"
                            }
                        },
                    ) { item ->
                        when (item) {
                            is FlatHistoryItem.RemoteHeader -> {
                                val sectionMediaItems = remember(flatRemoteItems, item.sectionIndex) {
                                    flatRemoteItems
                                        .filterIsInstance<FlatHistoryItem.RemoteSong>()
                                        .filter { it.sectionIndex == item.sectionIndex }
                                        .map { it.song.toMediaItem() }
                                }
                                NavigationTitle(
                                    title = item.title,
                                    label = pluralStringResource(R.plurals.n_song, item.count, item.count),
                                    onPlayAllClick = if (sectionMediaItems.isNotEmpty()) {
                                        {
                                            playerConnection.playQueue(
                                                ListQueue(
                                                    title = item.title,
                                                    items = sectionMediaItems,
                                                )
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onShuffleClick = if (sectionMediaItems.size > 1) {
                                        {
                                            playerConnection.playQueue(
                                                ListQueue(
                                                    title = item.title,
                                                    items = sectionMediaItems.shuffled(),
                                                )
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .widthIn(max = 720.dp)
                                        .fillMaxWidth()
                                        .animateItem(),
                                )
                            }
                            is FlatHistoryItem.RemoteSong -> {
                                val song = item.song
                                YouTubeListItem(
                                    item = song,
                                    isActive = song.id == mediaMetadataId,
                                    isPlaying = isPlaying,
                                    shape = listItemShape(item.index, item.sectionSize),
                                    trailingContent = {
                                        IconButton(onClick = { onShowRemoteSongMenu(song) }) {
                                            Icon(
                                                painter = painterResource(R.drawable.more_vert),
                                                contentDescription = null,
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .widthIn(max = 720.dp)
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                if (song.id == mediaMetadataId) {
                                                    playerConnection.togglePlayPause()
                                                } else {
                                                    playerConnection.playQueue(
                                                        YouTubeQueue.radio(song.toMediaMetadata())
                                                    )
                                                }
                                            },
                                            onLongClick = { onShowRemoteSongMenu(song) },
                                        )
                                        .animateItem(),
                                )
                            }
                            else -> Unit
                        }
                    }
                }
            }
        } else {
            if (flatLocalItems.isEmpty()) {
                item(key = "local_empty", contentType = "empty") {
                    val isFilteredEmpty = queryText.isNotEmpty()
                    HistoryEmptyStateCard(
                        iconRes = if (isFilteredEmpty) R.drawable.search_off else R.drawable.music_history,
                        badgeShape = if (isFilteredEmpty) {
                            MaterialShapes.Cookie4Sided.toShape()
                        } else {
                            MaterialShapes.Cookie7Sided.toShape()
                        },
                        title = stringResource(
                            if (isFilteredEmpty) R.string.no_results_found else R.string.history_empty_local_title
                        ),
                        description = if (isFilteredEmpty) "" else stringResource(R.string.history_empty_local_desc),
                    )
                }
            } else {
                items(
                    items = flatLocalItems,
                    key = { item ->
                        when (item) {
                            is FlatHistoryItem.LocalHeader -> "local_header_${item.dateAgo}"
                            is FlatHistoryItem.LocalSong -> item.event.event.id
                            else -> item.hashCode()
                        }
                    },
                    contentType = { item ->
                        when (item) {
                            is FlatHistoryItem.LocalHeader -> "header"
                            is FlatHistoryItem.LocalSong -> "local_song"
                            else -> "unknown"
                        }
                    },
                ) { item ->
                    when (item) {
                        is FlatHistoryItem.LocalHeader -> {
                            val sectionTitle = dateAgoToString(item.dateAgo)
                            val sectionMediaItems = remember(flatLocalItems, item.dateAgo) {
                                flatLocalItems
                                    .filterIsInstance<FlatHistoryItem.LocalSong>()
                                    .filter { it.dateAgo == item.dateAgo }
                                    .map { it.event.song.toMediaItem() }
                            }
                            NavigationTitle(
                                title = sectionTitle,
                                label = pluralStringResource(R.plurals.n_song, item.count, item.count),
                                onPlayAllClick = if (sectionMediaItems.isNotEmpty() && !inSelectMode) {
                                    {
                                        playerConnection.playQueue(
                                            ListQueue(
                                                title = sectionTitle,
                                                items = sectionMediaItems,
                                            )
                                        )
                                    }
                                } else {
                                    null
                                },
                                onShuffleClick = if (sectionMediaItems.size > 1 && !inSelectMode) {
                                    {
                                        playerConnection.playQueue(
                                            ListQueue(
                                                title = sectionTitle,
                                                items = sectionMediaItems.shuffled(),
                                            )
                                        )
                                    }
                                } else {
                                    null
                                },
                                modifier = Modifier
                                    .widthIn(max = 720.dp)
                                    .fillMaxWidth()
                                    .animateItem(),
                            )
                        }
                        is FlatHistoryItem.LocalSong -> {
                            val event = item.event
                            val isSelected = event.event.id in selection
                            SongListItem(
                                song = event.song,
                                isActive = event.song.id == mediaMetadataId,
                                isPlaying = isPlaying,
                                showInLibraryIcon = true,
                                showDownloadIcon = false,
                                shape = listItemShape(item.index, item.sectionSize),
                                trailingContent = {
                                    if (inSelectMode) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                onCheckedChange(event.event.id, checked)
                                            },
                                        )
                                    } else {
                                        IconButton(onClick = { onShowLocalSongMenu(event) }) {
                                            Icon(
                                                painter = painterResource(R.drawable.more_vert),
                                                contentDescription = null,
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .widthIn(max = 720.dp)
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            if (inSelectMode) {
                                                onCheckedChange(event.event.id, !isSelected)
                                            } else if (event.song.id == mediaMetadataId) {
                                                playerConnection.togglePlayPause()
                                            } else {
                                                playerConnection.playQueue(
                                                    ListQueue(
                                                        title = dateAgoToString(item.dateAgo),
                                                        items = flatLocalItems
                                                            .filterIsInstance<FlatHistoryItem.LocalSong>()
                                                            .filter { it.dateAgo == item.dateAgo }
                                                            .map { it.event.song.toMediaItem() },
                                                        startIndex = item.index,
                                                    )
                                                )
                                            }
                                        },
                                        onLongClick = {
                                            if (!inSelectMode) {
                                                onEnterSelectMode(event.event.id)
                                            }
                                        },
                                    )
                                    .animateItem(),
                            )
                        }
                        else -> Unit
                    }
                }
            }
        }

        item(key = "bottom_spacer_history", contentType = "spacer") {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistorySourceSwitcher(
    selectedSource: HistorySource,
    onSourceSelected: (HistorySource) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val options = listOf(
        Triple(HistorySource.LOCAL, R.string.local_history, R.drawable.phone_android),
        Triple(HistorySource.REMOTE, R.string.history_youtube_music, R.drawable.globe),
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, (source, labelRes, iconRes) ->
            val isSelected = selectedSource == source
            ToggleButton(
                checked = isSelected,
                onCheckedChange = {
                    if (!isSelected) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSourceSelected(source)
                    }
                },
                modifier = Modifier
                    .weight(if (source == HistorySource.LOCAL) 0.8f else 1.2f)
                    .height(48.dp)
                    .semantics { role = Role.RadioButton },
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    checkedContainerColor = MaterialTheme.colorScheme.primary,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                shapes = if (index == 0) {
                    ButtonGroupDefaults.connectedLeadingButtonShapes()
                } else {
                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            ) {
                Icon(
                    painter = painterResource(if (isSelected) R.drawable.check else iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistorySyncCard(
    isLoggedIn: Boolean,
    pendingOfflineCount: Int,
    forceSyncState: ForceSyncState,
    onForceSync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val cookieShape = MaterialShapes.Cookie9Sided.toShape()
    val targetContainerColor = when {
        forceSyncState is ForceSyncState.Failed -> MaterialTheme.colorScheme.errorContainer
        forceSyncState is ForceSyncState.Syncing ||
            (forceSyncState is ForceSyncState.Completed &&
                (forceSyncState.syncedMissingCount > 0 || forceSyncState.syncedOfflineCount > 0)) ->
            MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainerColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "sync_card_bg",
    )
    val badgeBg = when {
        forceSyncState is ForceSyncState.Failed -> MaterialTheme.colorScheme.error
        forceSyncState is ForceSyncState.Syncing || pendingOfflineCount > 0 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeContent = when {
        forceSyncState is ForceSyncState.Failed -> MaterialTheme.colorScheme.onError
        forceSyncState is ForceSyncState.Syncing || pendingOfflineCount > 0 -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    val statusSubtitle = when {
        !isLoggedIn -> stringResource(R.string.history_sync_card_signed_out)
        forceSyncState is ForceSyncState.Syncing -> {
            if (forceSyncState.drainingOffline || forceSyncState.total <= 0) {
                stringResource(R.string.history_sync_draining_offline)
            } else {
                val base = stringResource(
                    R.string.history_sync_progress,
                    forceSyncState.current,
                    forceSyncState.total,
                )
                val title = forceSyncState.currentSongTitle
                if (!title.isNullOrBlank()) "$base · $title" else base
            }
        }
        forceSyncState is ForceSyncState.Completed -> {
            val totalSynced = forceSyncState.syncedOfflineCount + forceSyncState.syncedMissingCount
            when {
                forceSyncState.failedCount > 0 -> stringResource(
                    R.string.history_sync_completed_partial_failed,
                    totalSynced,
                    forceSyncState.failedCount,
                )
                forceSyncState.syncedMissingCount > 0 && forceSyncState.syncedOfflineCount > 0 ->
                    stringResource(
                        R.string.history_sync_completed_counts,
                        forceSyncState.syncedMissingCount,
                        forceSyncState.syncedOfflineCount,
                    )
                forceSyncState.syncedMissingCount > 0 ->
                    stringResource(R.string.history_sync_completed_missing, forceSyncState.syncedMissingCount)
                forceSyncState.syncedOfflineCount > 0 ->
                    stringResource(R.string.history_sync_completed_offline, forceSyncState.syncedOfflineCount)
                else -> stringResource(R.string.history_sync_already_up_to_date)
            }
        }
        forceSyncState is ForceSyncState.NotLoggedIn -> stringResource(R.string.history_sync_card_signed_out)
        forceSyncState is ForceSyncState.PausedInPrivacy -> stringResource(R.string.history_sync_card_paused)
        forceSyncState is ForceSyncState.Failed -> {
            val msg = forceSyncState.message
            if (!msg.isNullOrBlank()) "${stringResource(R.string.history_sync_failed)} · $msg"
            else stringResource(R.string.history_sync_failed)
        }
        pendingOfflineCount > 0 -> stringResource(R.string.history_sync_queued_offline, pendingOfflineCount)
        else -> stringResource(R.string.history_sync_card_ready)
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(cookieShape)
                        .background(badgeBg),
                ) {
                    if (forceSyncState is ForceSyncState.Syncing) {
                        LoadingIndicator(
                            modifier = Modifier.size(28.dp),
                            color = badgeContent,
                        )
                    } else {
                        val iconRes = when (forceSyncState) {
                            is ForceSyncState.Completed ->
                                if (forceSyncState.failedCount == 0) R.drawable.check else R.drawable.cloud_sync
                            else -> R.drawable.cloud_sync
                        }
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = badgeContent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.history_sync_card_title),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = if (forceSyncState is ForceSyncState.Failed) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = statusSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (forceSyncState is ForceSyncState.Failed) {
                            MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (isLoggedIn) {
                    FilledTonalButton(
                        enabled = forceSyncState !is ForceSyncState.Syncing,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onForceSync()
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.sync),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.history_force_sync),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = forceSyncState is ForceSyncState.Syncing,
                enter = expandVertically(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) + fadeIn(),
                exit = shrinkVertically(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(),
            ) {
                val syncingState = forceSyncState as? ForceSyncState.Syncing
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    if (syncingState != null && !syncingState.drainingOffline && syncingState.total > 0) {
                        LinearWavyProgressIndicator(
                            progress = {
                                (syncingState.current.toFloat() / syncingState.total.toFloat()).coerceIn(0f, 1f)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearWavyProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySearchPill(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onClear: () -> Unit,
    onSearchIme: () -> Unit,
    focusRequester: FocusRequester,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 6.dp)
            .height(44.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
        ) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.weight(1f),
            ) {
                if (query.text.isEmpty()) {
                    Text(
                        text = stringResource(R.string.history_search_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchIme() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            if (query.text.isNotEmpty()) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistoryEmptyStateCard(
    iconRes: Int,
    badgeShape: Shape,
    title: String,
    description: String,
    actionLabel: String? = null,
    actionIconRes: Int? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .widthIn(max = 720.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(badgeShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(32.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            if (description.isNotBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (actionLabel != null && onAction != null) {
                FilledTonalButton(
                    onClick = onAction,
                    shape = CircleShape,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    if (actionIconRes != null) {
                        Icon(
                            painter = painterResource(actionIconRes),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                    }
                    Text(text = actionLabel)
                }
            }
        }
    }
}
