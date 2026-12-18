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
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.MediumFlexibleTopAppBar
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import androidx.media3.common.MediaItem
import androidx.navigation.NavController
import com.music.innertube.models.SongItem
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
import com.music.vivi.ui.theme.LocalPureBlack
import com.music.vivi.ui.utils.backToMain
import com.music.vivi.ui.utils.rememberReducedMotion
import com.music.vivi.utils.listItemShape
import com.music.vivi.utils.rememberPreference
import com.music.vivi.viewmodels.DateAgo
import com.music.vivi.viewmodels.FlatHistoryItem
import com.music.vivi.viewmodels.ForceSyncState
import com.music.vivi.viewmodels.HistoryViewModel
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.yield

private val HistoryMaxContentWidth = 720.dp
private val HistoryItemCornerRadius = 20.dp
private val HistoryFabBottomClearance = 88.dp

private enum class HistoryBarMode { TITLE, SEARCH, SELECTION }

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
    val keyboardController = LocalSoftwareKeyboardController.current
    val reducedMotion = rememberReducedMotion()
    val isPureBlack = LocalPureBlack.current
    val playerConnection = LocalPlayerConnection.current ?: return

    val isPlaying by playerConnection.isEffectivelyPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val historySource by viewModel.historySource.collectAsState()
    val flatLocalItems by viewModel.flatLocalItems.collectAsState()
    val flatRemoteItems by viewModel.flatRemoteItems.collectAsState()
    val allEvents by viewModel.filteredFlatEvents.collectAsState()
    val isRefreshingRemote by viewModel.isRefreshingRemote.collectAsState()
    val pendingOfflineCount by viewModel.pendingOfflineCount.collectAsState()
    val forceSyncState by viewModel.forceSyncState.collectAsState()

    val innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
    val isLoggedIn = remember(innerTubeCookie) {
        "SAPISID" in parseCookieString(innerTubeCookie)
    }

    var inSelectMode by rememberSaveable { mutableStateOf(false) }
    val selection = rememberSaveable(
        saver = listSaver<MutableList<Long>, Long>(
            save = { it.toList() },
            restore = { it.toMutableStateList() },
        ),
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
            yield()
            runCatching { focusRequester.requestFocus() }
        }
    }
    LaunchedEffect(query.text) {
        viewModel.searchQuery.value = query.text
    }
    LaunchedEffect(allEvents) {
        selection.fastForEachReversed { eventId ->
            if (allEvents.none { it.event.id == eventId }) {
                selection.remove(eventId)
            }
        }
    }
    LaunchedEffect(playerConnection) {
        viewModel.bindPlayerConnection(playerConnection)
    }

    // Selection takes priority over search so Back exits selection before dismissing search.
    if (inSelectMode) {
        BackHandler(onBack = onExitSelectionMode)
    } else if (isSearching) {
        BackHandler {
            isSearching = false
            query = TextFieldValue()
        }
    }

    val barMode = when {
        inSelectMode -> HistoryBarMode.SELECTION
        isSearching -> HistoryBarMode.SEARCH
        else -> HistoryBarMode.TITLE
    }

    val lazyListState = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val surfaceColor = if (isPureBlack) Color.Black else MaterialTheme.colorScheme.surface
    val scrolledBarColor = if (isPureBlack) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val topAppBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = surfaceColor,
        scrolledContainerColor = scrolledBarColor,
        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    val remoteSongItems = remember(flatRemoteItems) {
        flatRemoteItems.filterIsInstance<FlatHistoryItem.RemoteSong>()
    }
    val localSectionMedia = remember(flatLocalItems) {
        flatLocalItems
            .filterIsInstance<FlatHistoryItem.LocalSong>()
            .groupBy { it.dateAgo }
            .mapValues { (_, rows) -> rows.map { it.event.song.toMediaItem() } }
    }
    val remoteSectionMedia = remember(remoteSongItems) {
        remoteSongItems
            .groupBy { it.sectionIndex }
            .mapValues { (_, rows) -> rows.map { it.song.toMediaItem() } }
    }

    val activeSongCount = if (historySource == HistorySource.REMOTE) {
        if (isLoggedIn) remoteSongItems.size else 0
    } else {
        allEvents.size
    }
    val headerSubtitle = buildHeaderSubtitle(
        historySource = historySource,
        isLoggedIn = isLoggedIn,
        songCount = activeSongCount,
        pendingOfflineCount = pendingOfflineCount,
    )

    val switchSource: (HistorySource) -> Unit = { target ->
        viewModel.historySource.value = target
        if (target == HistorySource.REMOTE && isLoggedIn && viewModel.historyPage.value == null) {
            viewModel.fetchRemoteHistory()
        }
    }

    val dateAgoFormatter = remember { DateTimeFormatter.ofPattern("yyyy/MM") }
    fun dateAgoToString(dateAgo: DateAgo): String = when (dateAgo) {
        DateAgo.Today -> context.getString(R.string.today)
        DateAgo.Yesterday -> context.getString(R.string.yesterday)
        DateAgo.ThisWeek -> context.getString(R.string.this_week)
        DateAgo.LastWeek -> context.getString(R.string.last_week)
        is DateAgo.Other -> dateAgo.date.format(dateAgoFormatter)
    }

    val showSyncBanner = when {
        forceSyncState is ForceSyncState.Syncing -> true
        forceSyncState is ForceSyncState.Completed -> true
        forceSyncState is ForceSyncState.Failed -> true
        forceSyncState is ForceSyncState.PausedInPrivacy -> true
        isLoggedIn && pendingOfflineCount > 0 -> true
        else -> false
    }

    val rootNestedScroll = if (barMode == HistoryBarMode.TITLE) {
        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaceColor)
            .then(rootNestedScroll),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val modeEffects = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedContent(
                targetState = barMode,
                transitionSpec = {
                    fadeIn(animationSpec = modeEffects) togetherWith fadeOut(animationSpec = modeEffects)
                },
                label = "history_top_bar",
            ) { mode ->
                when (mode) {
                    HistoryBarMode.TITLE -> {
                        MediumFlexibleTopAppBar(
                            title = {
                                Text(
                                    text = stringResource(R.string.history),
                                    style = MaterialTheme.typography.headlineSmallEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            subtitle = {
                                Text(
                                    text = headerSubtitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = if (isLoggedIn && pendingOfflineCount > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            navigationIcon = {
                                LongClickableIconButton(
                                    onClick = { navController.navigateUp() },
                                    onLongClick = { navController.backToMain() },
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.arrow_back),
                                        contentDescription = stringResource(R.string.close),
                                    )
                                }
                            },
                            actions = {
                                HistoryTitleActions(
                                    isLoggedIn = isLoggedIn,
                                    forceSyncState = forceSyncState,
                                    pendingOfflineCount = pendingOfflineCount,
                                    onForceSync = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.forceSyncMissingHistory()
                                    },
                                    onOpenSearch = { isSearching = true },
                                )
                            },
                            windowInsets = TopAppBarDefaults.windowInsets,
                            colors = topAppBarColors,
                            scrollBehavior = scrollBehavior,
                        )
                    }

                    HistoryBarMode.SEARCH -> {
                        TopAppBar(
                            title = {
                                HistorySearchPill(
                                    query = query,
                                    onQueryChange = { query = it },
                                    onClear = { query = TextFieldValue() },
                                    onSearchIme = { keyboardController?.hide() },
                                    focusRequester = focusRequester,
                                )
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = {
                                        isSearching = false
                                        query = TextFieldValue()
                                    },
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.arrow_back),
                                        contentDescription = stringResource(R.string.close),
                                    )
                                }
                            },
                            windowInsets = TopAppBarDefaults.windowInsets,
                            colors = topAppBarColors.copy(containerColor = scrolledBarColor),
                        )
                    }

                    HistoryBarMode.SELECTION -> {
                        val allSelected = allEvents.isNotEmpty() && selection.size == allEvents.size
                        TopAppBar(
                            title = {
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.n_selected,
                                        selection.size,
                                        selection.size,
                                    ),
                                    style = MaterialTheme.typography.titleLargeEmphasized.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = onExitSelectionMode,
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.close),
                                        contentDescription = stringResource(R.string.close),
                                    )
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = {
                                        if (allSelected) {
                                            selection.clear()
                                        } else {
                                            selection.clear()
                                            selection.addAll(allEvents.map { it.event.id })
                                        }
                                    },
                                    shapes = IconButtonDefaults.shapes(),
                                    colors = IconButtonDefaults.iconButtonColors(
                                        contentColor = if (allSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    ),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.select_all),
                                        contentDescription = stringResource(R.string.spotify_select_all),
                                    )
                                }
                                IconButton(
                                    enabled = selection.isNotEmpty(),
                                    shapes = IconButtonDefaults.shapes(),
                                    onClick = {
                                        val selectedIdSet = selection.toHashSet()
                                        val metadataList = allEvents
                                            .filter { it.event.id in selectedIdSet }
                                            .mapNotNull { it.song.toMediaItem().metadata }
                                        menuState.show {
                                            SelectionMediaMetadataMenu(
                                                songSelection = metadataList,
                                                onDismiss = menuState::dismiss,
                                                clearAction = onExitSelectionMode,
                                                currentItems = emptyList(),
                                            )
                                        }
                                    },
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.more_vert),
                                        contentDescription = stringResource(R.string.more_options),
                                    )
                                }
                            },
                            windowInsets = TopAppBarDefaults.windowInsets,
                            colors = topAppBarColors.copy(containerColor = scrolledBarColor),
                        )
                    }
                }
            }

            HistoryPullRefreshContainer(
                pullRefreshEnabled = historySource == HistorySource.REMOTE && isLoggedIn,
                isRefreshing = isRefreshingRemote,
                onRefresh = viewModel::fetchRemoteHistory,
                reducedMotion = reducedMotion,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
            ) {
                HistoryFeedContent(
                    lazyListState = lazyListState,
                    historySource = historySource,
                    isLoggedIn = isLoggedIn,
                    isRefreshingRemote = isRefreshingRemote,
                    queryText = query.text,
                    showSyncBanner = showSyncBanner,
                    pendingOfflineCount = pendingOfflineCount,
                    forceSyncState = forceSyncState,
                    flatLocalItems = flatLocalItems,
                    flatRemoteItems = flatRemoteItems,
                    localSectionMedia = localSectionMedia,
                    remoteSectionMedia = remoteSectionMedia,
                    inSelectMode = inSelectMode,
                    selection = selection,
                    mediaMetadataId = mediaMetadata?.id,
                    isPlaying = isPlaying,
                    isPureBlack = isPureBlack,
                    reducedMotion = reducedMotion,
                    dateAgoToString = ::dateAgoToString,
                    onSelectSource = switchSource,
                    onForceSync = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.forceSyncMissingHistory()
                    },
                    onDismissSyncStatus = viewModel::dismissForceSyncStatus,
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
        }

        val fabVisible = if (historySource == HistorySource.REMOTE) {
            isLoggedIn && remoteSongItems.isNotEmpty()
        } else {
            allEvents.isNotEmpty()
        }
        HideOnScrollFAB(
            visible = fabVisible && !inSelectMode,
            lazyListState = lazyListState,
            icon = R.drawable.shuffle,
            onClick = {
                val itemsToShuffle = if (historySource == HistorySource.REMOTE) {
                    remoteSongItems.map { it.song.toMediaItem() }
                } else {
                    allEvents.map { it.song.toMediaItem() }
                }
                if (itemsToShuffle.isNotEmpty()) {
                    playerConnection.playQueue(
                        ListQueue(
                            title = context.getString(R.string.history),
                            items = itemsToShuffle.shuffled(),
                        ),
                    )
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun buildHeaderSubtitle(
    historySource: HistorySource,
    isLoggedIn: Boolean,
    songCount: Int,
    pendingOfflineCount: Int,
): String {
    val base = when {
        historySource == HistorySource.REMOTE && !isLoggedIn -> stringResource(R.string.history_youtube_music)
        songCount > 0 -> pluralStringResource(R.plurals.n_song, songCount, songCount)
        historySource == HistorySource.REMOTE -> stringResource(R.string.history_youtube_music)
        else -> stringResource(R.string.local_history)
    }
    return if (isLoggedIn && pendingOfflineCount > 0) {
        "$base · ${stringResource(R.string.history_sync_queued_offline, pendingOfflineCount)}"
    } else {
        base
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistoryTitleActions(
    isLoggedIn: Boolean,
    forceSyncState: ForceSyncState,
    pendingOfflineCount: Int,
    onForceSync: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(end = 8.dp),
    ) {
        if (isLoggedIn) {
            val isSyncing = forceSyncState is ForceSyncState.Syncing
            val highlightSync = isSyncing || pendingOfflineCount > 0
            FilledTonalIconButton(
                enabled = !isSyncing,
                onClick = onForceSync,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = if (highlightSync) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (highlightSync) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    disabledContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    disabledContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) {
                if (isSyncing) {
                    LoadingIndicator(
                        modifier = Modifier.size(22.dp),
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
            onClick = onOpenSearch,
            shapes = IconButtonDefaults.shapes(),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        ) {
            Icon(
                painter = painterResource(R.drawable.search),
                contentDescription = stringResource(R.string.search),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun HistoryPullRefreshContainer(
    pullRefreshEnabled: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val pullRefreshState = rememberPullToRefreshState()
    val density = LocalDensity.current
    val indicatorHeightPx = with(density) { 56.dp.toPx() }
    val topInsetPx = with(density) { 16.dp.toPx() }
    val rawFraction = if (isRefreshing) 1f else pullRefreshState.distanceFraction.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "history_pull_fraction",
    )

    PullToRefreshBox(
        state = pullRefreshState,
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        enabled = pullRefreshEnabled,
        modifier = modifier,
        indicator = {
            if (pullRefreshEnabled && animatedFraction > 0.001f) {
                val yOffset = lerp(-indicatorHeightPx, topInsetPx, animatedFraction)
                val indicatorModifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, yOffset.toInt()) }
                if (isRefreshing) {
                    ContainedLoadingIndicator(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        indicatorColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = indicatorModifier,
                    )
                } else {
                    ContainedLoadingIndicator(
                        progress = { animatedFraction },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        indicatorColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = indicatorModifier,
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
    showSyncBanner: Boolean,
    pendingOfflineCount: Int,
    forceSyncState: ForceSyncState,
    flatLocalItems: List<FlatHistoryItem>,
    flatRemoteItems: List<FlatHistoryItem>,
    localSectionMedia: Map<DateAgo, List<MediaItem>>,
    remoteSectionMedia: Map<Int, List<MediaItem>>,
    inSelectMode: Boolean,
    selection: List<Long>,
    mediaMetadataId: String?,
    isPlaying: Boolean,
    isPureBlack: Boolean,
    reducedMotion: Boolean,
    dateAgoToString: (DateAgo) -> String,
    onSelectSource: (HistorySource) -> Unit,
    onForceSync: () -> Unit,
    onDismissSyncStatus: () -> Unit,
    onCheckedChange: (Long, Boolean) -> Unit,
    onEnterSelectMode: (Long) -> Unit,
    onShowLocalSongMenu: (EventWithSong) -> Unit,
    onShowRemoteSongMenu: (SongItem) -> Unit,
    playerConnection: PlayerConnection,
) {
    val layoutDirection = LocalLayoutDirection.current
    val basePadding = LocalPlayerAwareWindowInsets.current
        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
        .asPaddingValues()

    LazyColumn(
        state = lazyListState,
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(
            start = basePadding.calculateStartPadding(layoutDirection),
            end = basePadding.calculateEndPadding(layoutDirection),
            top = 4.dp,
            bottom = basePadding.calculateBottomPadding() + HistoryFabBottomClearance,
        ),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (!inSelectMode) {
            item(key = "history_controls", contentType = "controls") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .widthIn(max = HistoryMaxContentWidth)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    HistorySourceSwitcher(
                        selectedSource = historySource,
                        onSourceSelected = onSelectSource,
                        reducedMotion = reducedMotion,
                    )
                    AnimatedVisibility(
                        visible = showSyncBanner,
                        enter = expandVertically(
                            animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                        ) + fadeIn(
                            animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
                        ),
                        exit = shrinkVertically(
                            animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                        ) + fadeOut(
                            animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
                        ),
                    ) {
                        HistorySyncStatusBanner(
                            pendingOfflineCount = pendingOfflineCount,
                            forceSyncState = forceSyncState,
                            isPureBlack = isPureBlack,
                            reducedMotion = reducedMotion,
                            onForceSync = onForceSync,
                            onDismiss = onDismissSyncStatus,
                        )
                    }
                }
            }
        }

        if (historySource == HistorySource.REMOTE) {
            when {
                !isLoggedIn -> {
                    item(key = "remote_signed_out", contentType = "empty") {
                        HistoryEmptyStateCard(
                            iconRes = R.drawable.person,
                            badgeShape = MaterialShapes.Arch.toShape(),
                            title = stringResource(R.string.history_youtube_music),
                            description = stringResource(R.string.history_signed_out_desc),
                            isPureBlack = isPureBlack,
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
                                .padding(vertical = 64.dp),
                        ) {
                            ContainedLoadingIndicator(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                indicatorColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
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
                                if (isFilteredEmpty) R.string.no_results_found else R.string.history_empty_remote_title,
                            ),
                            description = if (isFilteredEmpty) "" else stringResource(R.string.history_empty_remote_desc),
                            isPureBlack = isPureBlack,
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
                                val sectionMediaItems = remoteSectionMedia[item.sectionIndex].orEmpty()
                                NavigationTitle(
                                    title = item.title,
                                    label = pluralStringResource(R.plurals.n_song, item.count, item.count),
                                    onPlayAllClick = sectionMediaItems.takeIf { it.isNotEmpty() }?.let { items ->
                                        {
                                            playerConnection.playQueue(
                                                ListQueue(title = item.title, items = items),
                                            )
                                        }
                                    },
                                    onShuffleClick = sectionMediaItems.takeIf { it.size > 1 }?.let { items ->
                                        {
                                            playerConnection.playQueue(
                                                ListQueue(title = item.title, items = items.shuffled()),
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .widthIn(max = HistoryMaxContentWidth)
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
                                    shape = listItemShape(item.index, item.sectionSize, HistoryItemCornerRadius),
                                    trailingContent = {
                                        IconButton(
                                            onClick = { onShowRemoteSongMenu(song) },
                                            shapes = IconButtonDefaults.shapes(),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.more_vert),
                                                contentDescription = stringResource(R.string.more_options),
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .widthIn(max = HistoryMaxContentWidth)
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                if (song.id == mediaMetadataId) {
                                                    playerConnection.togglePlayPause()
                                                } else {
                                                    playerConnection.playQueue(
                                                        YouTubeQueue.radio(song.toMediaMetadata()),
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
                            if (isFilteredEmpty) R.string.no_results_found else R.string.history_empty_local_title,
                        ),
                        description = if (isFilteredEmpty) "" else stringResource(R.string.history_empty_local_desc),
                        isPureBlack = isPureBlack,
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
                            val sectionMediaItems = localSectionMedia[item.dateAgo].orEmpty()
                            NavigationTitle(
                                title = sectionTitle,
                                label = pluralStringResource(R.plurals.n_song, item.count, item.count),
                                onPlayAllClick = sectionMediaItems.takeIf { it.isNotEmpty() && !inSelectMode }?.let { items ->
                                    {
                                        playerConnection.playQueue(
                                            ListQueue(title = sectionTitle, items = items),
                                        )
                                    }
                                },
                                onShuffleClick = sectionMediaItems.takeIf { it.size > 1 && !inSelectMode }?.let { items ->
                                    {
                                        playerConnection.playQueue(
                                            ListQueue(title = sectionTitle, items = items.shuffled()),
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .widthIn(max = HistoryMaxContentWidth)
                                    .fillMaxWidth()
                                    .animateItem(),
                            )
                        }

                        is FlatHistoryItem.LocalSong -> {
                            val event = item.event
                            val isSelected = event.event.id in selection
                            val sectionMediaItems = localSectionMedia[item.dateAgo].orEmpty()
                            SongListItem(
                                song = event.song,
                                isActive = event.song.id == mediaMetadataId,
                                isPlaying = isPlaying,
                                isSelected = isSelected,
                                isSwipeable = !inSelectMode,
                                showInLibraryIcon = true,
                                showDownloadIcon = false,
                                shape = listItemShape(item.index, item.sectionSize, HistoryItemCornerRadius),
                                trailingContent = {
                                    if (inSelectMode) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .padding(end = 12.dp)
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                                    },
                                                ),
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    painter = painterResource(R.drawable.check),
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    } else {
                                        IconButton(
                                            onClick = { onShowLocalSongMenu(event) },
                                            shapes = IconButtonDefaults.shapes(),
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.more_vert),
                                                contentDescription = stringResource(R.string.more_options),
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .widthIn(max = HistoryMaxContentWidth)
                                    .fillMaxWidth()
                                    .then(
                                        if (inSelectMode) Modifier.semantics { selected = isSelected } else Modifier,
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            if (inSelectMode) {
                                                onCheckedChange(event.event.id, !isSelected)
                                            } else if (event.song.id == mediaMetadataId) {
                                                playerConnection.togglePlayPause()
                                            } else if (sectionMediaItems.isNotEmpty()) {
                                                playerConnection.playQueue(
                                                    ListQueue(
                                                        title = dateAgoToString(item.dateAgo),
                                                        items = sectionMediaItems,
                                                        startIndex = item.index.coerceIn(0, sectionMediaItems.lastIndex),
                                                    ),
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
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistorySourceSwitcher(
    selectedSource: HistorySource,
    onSourceSelected: (HistorySource) -> Unit,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val iconEffects = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec<Float>()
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
                    .weight(if (source == HistorySource.LOCAL) 0.84f else 1.16f)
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
                AnimatedContent(
                    targetState = isSelected,
                    transitionSpec = {
                        (fadeIn(iconEffects) + scaleIn(initialScale = 0.75f, animationSpec = iconEffects))
                            .togetherWith(fadeOut(iconEffects) + scaleOut(targetScale = 0.75f, animationSpec = iconEffects))
                    },
                    label = "history_source_icon",
                ) { selected ->
                    Icon(
                        painter = painterResource(if (selected) R.drawable.check else iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.size(6.dp))
                Text(
                    text = stringResource(labelRes),
                    style = if (isSelected) {
                        MaterialTheme.typography.labelLargeEmphasized
                    } else {
                        MaterialTheme.typography.labelLarge
                    },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistorySyncStatusBanner(
    pendingOfflineCount: Int,
    forceSyncState: ForceSyncState,
    isPureBlack: Boolean,
    reducedMotion: Boolean,
    onForceSync: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cookieShape = MaterialShapes.Cookie9Sided.toShape()
    val colorSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec<Color>()
    val isSyncing = forceSyncState is ForceSyncState.Syncing
    val isFailed = forceSyncState is ForceSyncState.Failed
    val isCompleted = forceSyncState is ForceSyncState.Completed
    val isCompletedClean = forceSyncState is ForceSyncState.Completed && forceSyncState.failedCount == 0
    val isPaused = forceSyncState is ForceSyncState.PausedInPrivacy
    val canDismiss = isCompleted || isFailed || isPaused

    val targetContainer = when {
        isFailed -> MaterialTheme.colorScheme.errorContainer
        isSyncing -> MaterialTheme.colorScheme.secondaryContainer
        isCompletedClean -> MaterialTheme.colorScheme.primaryContainer
        isPureBlack -> MaterialTheme.colorScheme.surfaceContainerLowest
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val targetContent = when {
        isFailed -> MaterialTheme.colorScheme.onErrorContainer
        isSyncing -> MaterialTheme.colorScheme.onSecondaryContainer
        isCompletedClean -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val containerColor by animateColorAsState(targetContainer, colorSpec, label = "sync_banner_bg")
    val contentColor by animateColorAsState(targetContent, colorSpec, label = "sync_banner_fg")

    val badgeBg = when {
        isFailed -> MaterialTheme.colorScheme.error
        isSyncing -> MaterialTheme.colorScheme.primary
        isCompletedClean -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeFg = when {
        isFailed -> MaterialTheme.colorScheme.onError
        isSyncing -> MaterialTheme.colorScheme.onPrimary
        isCompletedClean -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    val statusText = when {
        forceSyncState is ForceSyncState.Syncing -> {
            if (forceSyncState.drainingOffline || forceSyncState.total <= 0) {
                stringResource(R.string.history_sync_draining_offline)
            } else {
                val progress = stringResource(
                    R.string.history_sync_progress,
                    forceSyncState.current,
                    forceSyncState.total,
                )
                val title = forceSyncState.currentSongTitle
                if (!title.isNullOrBlank()) "$progress · $title" else progress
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

        forceSyncState is ForceSyncState.PausedInPrivacy -> stringResource(R.string.history_sync_card_paused)
        forceSyncState is ForceSyncState.Failed -> {
            val msg = forceSyncState.message
            if (!msg.isNullOrBlank()) "${stringResource(R.string.history_sync_failed)} · $msg"
            else stringResource(R.string.history_sync_failed)
        }

        pendingOfflineCount > 0 -> stringResource(R.string.history_sync_queued_offline, pendingOfflineCount)
        else -> return
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(cookieShape)
                        .background(badgeBg),
                ) {
                    if (isSyncing) {
                        LoadingIndicator(
                            modifier = Modifier.size(24.dp),
                            color = badgeFg,
                        )
                    } else {
                        Icon(
                            painter = painterResource(
                                if (isCompletedClean) R.drawable.check else R.drawable.cloud_sync,
                            ),
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.history_sync_card_title),
                        style = MaterialTheme.typography.titleSmallEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = contentColor.copy(alpha = 0.85f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (isFailed || (!isSyncing && !isPaused && !isCompleted && pendingOfflineCount > 0)) {
                    FilledTonalButton(
                        onClick = onForceSync,
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isFailed) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = if (isFailed) {
                                MaterialTheme.colorScheme.onError
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                        ),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Text(
                            text = stringResource(if (isFailed) R.string.retry else R.string.history_force_sync),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                        )
                    }
                }

                if (canDismiss) {
                    IconButton(
                        onClick = onDismiss,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = stringResource(R.string.dismiss),
                            tint = contentColor.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isSyncing,
                enter = expandVertically(
                    animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                ) + fadeIn(
                    animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
                ),
                exit = shrinkVertically(
                    animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec(),
                ) + fadeOut(
                    animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec(),
                ),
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
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HistorySearchPill(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onClear: () -> Unit,
    onSearchIme: () -> Unit,
    focusRequester: FocusRequester,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 8.dp)
            .height(48.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 4.dp),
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
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.close),
                        contentDescription = stringResource(R.string.detail_clear_search),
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
    isPureBlack: Boolean,
    actionLabel: String? = null,
    actionIconRes: Int? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = if (isPureBlack) {
            MaterialTheme.colorScheme.surfaceContainerLowest
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier
            .widthIn(max = HistoryMaxContentWidth)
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
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .height(44.dp),
                ) {
                    if (actionIconRes != null) {
                        Icon(
                            painter = painterResource(actionIconRes),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                    }
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                    )
                }
            }
        }
    }
}
