/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.viewmodels

import kotlinx.coroutines.flow.combine
import androidx.compose.runtime.Stable
import androidx.compose.runtime.Immutable
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.pages.HistoryPage
import com.music.vivi.constants.HideVideoSongsKey
import com.music.vivi.constants.HistorySource
import com.music.vivi.constants.InnerTubeCookieKey
import com.music.vivi.constants.PauseListenHistoryKey
import com.music.innertube.utils.parseCookieString
import com.music.vivi.db.MusicDatabase
import com.music.vivi.playback.PlayerConnection
import com.music.vivi.playback.reporting.ForceDrainResult
import com.music.vivi.playback.reporting.ViViXYouTubePlaybackTrackingGateway
import com.music.vivi.playback.reporting.WatchTimeSegments
import com.music.vivi.utils.dataStore
import com.music.vivi.utils.reportException
import timber.log.Timber
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel
@Inject
constructor(
    @ApplicationContext private val context: Context,
    val database: MusicDatabase,
) : ViewModel() {
    companion object {
        private const val TAG = "HistoryViewModel"
        private const val MAX_FORCE_SYNC_SONGS = 100
        private const val MAX_REMOTE_HISTORY_PAGES = 5
        private const val SYNC_ANCHOR_CONSECUTIVE_MATCHES = 5
        private const val MIN_FORCE_SYNC_WATCH_MS = 15_000L
        private const val FALLBACK_DURATION_MS = 180_000L
        private val YOUTUBE_VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")

        internal fun findMissingHistoryEvents(
            localEvents: List<com.music.vivi.db.entities.EventWithSong>,
            remoteIds: Set<String>,
            maxSongs: Int = MAX_FORCE_SYNC_SONGS,
            anchorMatches: Int = SYNC_ANCHOR_CONSECUTIVE_MATCHES,
        ): List<com.music.vivi.db.entities.EventWithSong> {
            val recentLocal = localEvents
                .filter {
                    val song = it.song.song
                    !song.isLocal && !song.isUploaded && YOUTUBE_VIDEO_ID_REGEX.matches(song.id)
                }
                .sortedWith(
                    compareByDescending<com.music.vivi.db.entities.EventWithSong> { it.event.timestamp }
                        .thenByDescending { it.event.id }
                )
                .distinctBy { it.song.song.id }

            if (remoteIds.isEmpty()) {
                return recentLocal.take(maxSongs).reversed()
            }

            // Walk newest-first and stop once we hit a solid run of synced plays so old history
            // beyond the fetched YTM window or manually removed from cloud is never re-uploaded.
            val missing = mutableListOf<com.music.vivi.db.entities.EventWithSong>()
            var consecutiveMatches = 0
            for (event in recentLocal) {
                if (event.song.song.id in remoteIds) {
                    consecutiveMatches++
                    if (consecutiveMatches >= anchorMatches) break
                } else {
                    consecutiveMatches = 0
                    missing += event
                    if (missing.size >= maxSongs) break
                }
            }
            return missing.reversed()
        }
    }
    var historySource = MutableStateFlow(HistorySource.LOCAL)

    private val today = LocalDate.now()
    private val thisMonday = today.with(DayOfWeek.MONDAY)
    private val lastMonday = thisMonday.minusDays(7)

    val historyPage = MutableStateFlow<HistoryPage?>(null)

    val events =
        context.dataStore.data
            .map { it[HideVideoSongsKey] ?: false }
            .distinctUntilChanged()
            .flatMapLatest { hideVideoSongs ->
                database
                    .events()
                    .map { events ->
                        events
                            .filter { !hideVideoSongs || !it.song.song.isVideo }
                            .groupBy {
                                val date = it.event.timestamp.toLocalDate()
                                val daysAgo = ChronoUnit.DAYS.between(date, today).toInt()
                                when {
                                    daysAgo == 0 -> DateAgo.Today
                                    daysAgo == 1 -> DateAgo.Yesterday
                                    date >= thisMonday -> DateAgo.ThisWeek
                                    date >= lastMonday -> DateAgo.LastWeek
                                    else -> DateAgo.Other(date.withDayOfMonth(1))
                                }
                            }.toSortedMap(
                                compareBy { dateAgo ->
                                    when (dateAgo) {
                                        DateAgo.Today -> 0L
                                        DateAgo.Yesterday -> 1L
                                        DateAgo.ThisWeek -> 2L
                                        DateAgo.LastWeek -> 3L
                                        is DateAgo.Other -> ChronoUnit.DAYS.between(dateAgo.date, today)
                                    }
                                },
                            ).mapValues { entry ->
                                entry.value.distinctBy { it.song.id }
                            }
                    }
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val flatEvents = events
        .map { map -> map.values.flatten() }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val searchQuery = MutableStateFlow("")

    val filteredEvents = combine(events, searchQuery) { eventsMap, queryText ->
        if (queryText.isEmpty()) {
            eventsMap
        } else {
            eventsMap.mapValues { (_, songs) ->
                songs.filter { event ->
                    event.song.song.title.contains(queryText, ignoreCase = true) ||
                            event.song.artists.any {
                                it.name.contains(queryText, ignoreCase = true)
                            }
                }
            }.filterValues { it.isNotEmpty() }
        }
    }.flowOn(Dispatchers.Default)
     .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val filteredFlatEvents = combine(flatEvents, searchQuery) { flatList, queryText ->
        if (queryText.isEmpty()) {
            flatList
        } else {
            flatList.filter { event ->
                event.song.song.title.contains(queryText, ignoreCase = true) ||
                        event.song.artists.any {
                            it.name.contains(queryText, ignoreCase = true)
                        }
            }
        }
    }.flowOn(Dispatchers.Default)
     .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * Pre-flattened list of local history items (headers + songs) ready for a single
     * LazyColumn `items {}` call. Computed on [Dispatchers.Default] so zero work
     * happens on the composition thread.
     */
    val flatLocalItems = filteredEvents
        .map { eventsMap ->
            val result = mutableListOf<FlatHistoryItem>()
            eventsMap.forEach { (dateAgo, dateEvents) ->
                result += FlatHistoryItem.LocalHeader(dateAgo, dateEvents.size)
                dateEvents.forEachIndexed { index, event ->
                    result += FlatHistoryItem.LocalSong(
                        event = event,
                        index = index,
                        sectionSize = dateEvents.size,
                        dateAgo = dateAgo
                    )
                }
            }
            result.toList()
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val filteredRemoteContent = combine(historyPage, searchQuery) { page, queryText ->
        if (queryText.isEmpty()) {
            page?.sections
        } else {
            page?.sections?.map { section ->
                section.copy(
                    songs = section.songs.filter { song ->
                        song.title.contains(queryText, ignoreCase = true) ||
                                song.artists.any { it.name.contains(queryText, ignoreCase = true) }
                    }
                )
            }?.filter { it.songs.isNotEmpty() }
        }
    }.flowOn(Dispatchers.Default)
     .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * Pre-flattened list of remote history items (section headers + songs) ready for a
     * single LazyColumn `items {}` call. Computed on [Dispatchers.Default].
     */
    val flatRemoteItems = filteredRemoteContent
        .map { sections ->
            val result = mutableListOf<FlatHistoryItem>()
            sections?.forEachIndexed { sectionIndex, section ->
                result += FlatHistoryItem.RemoteHeader(
                    title = section.title,
                    count = section.songs.size,
                    sectionIndex = sectionIndex,
                )
                section.songs.forEachIndexed { index, song ->
                    result += FlatHistoryItem.RemoteSong(
                        song = song,
                        index = index,
                        sectionSize = section.songs.size,
                        sectionTitle = section.title,
                        sectionIndex = sectionIndex,
                    )
                }
            }
            result.toList()
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _isRefreshingRemote = MutableStateFlow(false)
    val isRefreshingRemote: StateFlow<Boolean> = _isRefreshingRemote.asStateFlow()

    private val _pendingOfflineCount = MutableStateFlow(0)
    val pendingOfflineCount: StateFlow<Int> = _pendingOfflineCount.asStateFlow()

    private val _forceSyncState = MutableStateFlow<ForceSyncState>(ForceSyncState.Idle)
    val forceSyncState: StateFlow<ForceSyncState> = _forceSyncState.asStateFlow()

    private var boundPlayerConnection: PlayerConnection? = null
    private var fetchRemoteJob: Job? = null
    private var pendingCountJob: Job? = null
    private var forceSyncJob: Job? = null
    private var playbackRegisteredJob: Job? = null

    init {
        fetchRemoteHistory()
        // Auto-clear remote history when user logs out
        viewModelScope.launch(Dispatchers.IO) {
            context.dataStore.data
                .map { it[InnerTubeCookieKey] ?: "" }
                .distinctUntilChanged()
                .collect { cookie ->
                    if ("SAPISID" !in parseCookieString(cookie)) {
                        historyPage.value = null
                        historySource.value = HistorySource.LOCAL
                    }
                }
        }
    }

    fun fetchRemoteHistory() {
        if (fetchRemoteJob?.isActive == true) return
        Timber.tag(TAG).d("[HistorySync] fetchRemoteHistory() called — requesting YouTube.musicHistory()")
        fetchRemoteJob = viewModelScope.launch(Dispatchers.IO) {
            _isRefreshingRemote.value = true
            try {
                YouTube.musicHistory()
                    .onSuccess { page ->
                        val sections = page.sections.orEmpty()
                        val sectionCount = sections.size
                        val songCount = sections.sumOf { it.songs.size }
                        Timber.tag(TAG).i(
                            "[HistorySync] musicHistory() SUCCESS — %d sections, %d total songs",
                            sectionCount, songCount
                        )
                        historyPage.value = page
                    }
                    .onFailure { err ->
                        Timber.tag(TAG).e(err, "[HistorySync] musicHistory() FAILED")
                        reportException(err)
                    }
            } finally {
                _isRefreshingRemote.value = false
            }
        }
    }

    /**
     * Drains queued offline playback reports and forcefully registers any local-only
     * YouTube tracks from the local history database that are missing from remote YTM history.
     */
    fun forceSyncMissingHistory() {
        if (forceSyncJob?.isActive == true) return
        forceSyncJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val prefs = context.dataStore.data.first()
                if (!YouTube.hasSapCookieAuth()) {
                    _forceSyncState.value = ForceSyncState.NotLoggedIn
                    return@launch
                }
                if (prefs[PauseListenHistoryKey] == true) {
                    _forceSyncState.value = ForceSyncState.PausedInPrivacy
                    return@launch
                }

                val authSnapshot = YouTube.captureAuthSnapshot()
                _forceSyncState.value = ForceSyncState.Syncing(
                    drainingOffline = true,
                    current = 0,
                    total = 0,
                    currentSongTitle = null,
                )

                val drainResult = boundPlayerConnection?.service?.forceDrainYouTubeHistory()
                    ?: ForceDrainResult()

                val remotePage = YouTube.musicHistory().getOrElse { err ->
                    if (err is CancellationException) throw err
                    reportException(err)
                    _forceSyncState.value = ForceSyncState.Failed(
                        syncedOfflineCount = drainResult.syncedCount,
                        message = err.localizedMessage,
                    )
                    return@launch
                }
                historyPage.value = remotePage

                val remoteSections = remotePage.sections
                if (remoteSections == null) {
                    _forceSyncState.value = ForceSyncState.Failed(
                        syncedOfflineCount = drainResult.syncedCount,
                        message = null,
                    )
                    return@launch
                }

                val remoteIds = remoteSections
                    .flatMap { it.songs }
                    .mapTo(hashSetOf()) { it.id }

                var continuation = remotePage.continuation
                var fetchedPages = 1
                val seenContinuations = hashSetOf<String>()
                while (
                    !continuation.isNullOrBlank() &&
                    fetchedPages < MAX_REMOTE_HISTORY_PAGES &&
                    seenContinuations.add(continuation)
                ) {
                    val nextPage = YouTube.musicHistory(continuation = continuation).getOrElse { err ->
                        if (err is CancellationException) throw err
                        break
                    }
                    nextPage.sections.orEmpty().forEach { section ->
                        section.songs.forEach { remoteIds.add(it.id) }
                    }
                    continuation = nextPage.continuation
                    fetchedPages++
                }
                remoteIds.addAll(drainResult.syncedVideoIds)

                val missing = findMissingHistoryEvents(
                    localEvents = database.events().first(),
                    remoteIds = remoteIds,
                )

                if (missing.isEmpty()) {
                    _forceSyncState.value = ForceSyncState.Completed(
                        syncedOfflineCount = drainResult.syncedCount,
                        syncedMissingCount = 0,
                        failedCount = drainResult.failedCount,
                    )
                    if (drainResult.syncedCount > 0) {
                        delay(2500L)
                        fetchRemoteHistory()
                    }
                    return@launch
                }

                var missingSyncedCount = 0
                var missingFailedCount = 0
                missing.forEachIndexed { index, eventWithSong ->
                    currentCoroutineContext().ensureActive()
                    val song = eventWithSong.song.song
                    _forceSyncState.value = ForceSyncState.Syncing(
                        drainingOffline = false,
                        current = index + 1,
                        total = missing.size,
                        currentSongTitle = song.title,
                    )
                    val cpn = YouTube.generateCpn()
                    val tracking = ViViXYouTubePlaybackTrackingGateway.fetchWebRemixPlaybackTracking(
                        videoId = song.id,
                        clientPlaybackNonce = cpn,
                        authOverride = authSnapshot,
                    )
                    val playbackUrl = tracking?.playbackUrl
                    if (playbackUrl.isNullOrBlank()) {
                        missingFailedCount++
                    } else {
                        val registered = YouTube.registerPlaybackWithSession(
                            playbackTrackingUrl = playbackUrl,
                            clientPlaybackNonce = cpn,
                            currentMediaTime = "0",
                            format = null,
                            authSnapshot = authSnapshot,
                        )
                        if (!registered) {
                            missingFailedCount++
                        } else {
                            val watchtimeUrl = tracking.watchtimeUrl
                            if (!watchtimeUrl.isNullOrBlank()) {
                                val maxMs = song.duration
                                    .takeIf { it > 0 }
                                    ?.let { it * 1000L }
                                    ?: FALLBACK_DURATION_MS
                                val endMs = eventWithSong.event.playTime
                                    .coerceAtLeast(MIN_FORCE_SYNC_WATCH_MS)
                                    .coerceAtMost(maxMs.coerceAtLeast(MIN_FORCE_SYNC_WATCH_MS))
                                val formattedEnd = WatchTimeSegments.formatSeconds(endMs)
                                YouTube.registerWatchtimeWithSession(
                                    watchtimeTrackingUrl = watchtimeUrl,
                                    clientPlaybackNonce = cpn,
                                    startTimes = "0",
                                    endTimes = formattedEnd,
                                    currentMediaTime = formattedEnd,
                                    realTime = formattedEnd,
                                    final = true,
                                    format = null,
                                    authSnapshot = authSnapshot,
                                )
                            }
                            missingSyncedCount++
                        }
                    }
                    if (index < missing.lastIndex) {
                        delay(150L)
                    }
                }

                val totalSynced = drainResult.syncedCount + missingSyncedCount
                val totalFailed = drainResult.failedCount + missingFailedCount
                _forceSyncState.value = ForceSyncState.Completed(
                    syncedOfflineCount = drainResult.syncedCount,
                    syncedMissingCount = missingSyncedCount,
                    failedCount = totalFailed,
                )
                if (totalSynced > 0) {
                    delay(2500L)
                    fetchRemoteHistory()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                reportException(t)
                _forceSyncState.value = ForceSyncState.Failed(
                    syncedOfflineCount = 0,
                    message = t.localizedMessage,
                )
            }
        }
    }

    fun dismissForceSyncStatus() {
        if (_forceSyncState.value !is ForceSyncState.Syncing) {
            _forceSyncState.value = ForceSyncState.Idle
        }
    }

    /**
     * Call once from the screen when a [PlayerConnection] is available.
     * Collects [MusicService.playbackRegistered] and [MusicService.pendingYouTubeHistoryCount]
     * so auto-refresh and offline queue badges stay up to date.
     */
    fun bindPlayerConnection(playerConnection: PlayerConnection) {
        boundPlayerConnection = playerConnection
        pendingCountJob?.cancel()
        pendingCountJob = viewModelScope.launch {
            playerConnection.service.pendingYouTubeHistoryCount.collect { count ->
                _pendingOfflineCount.value = count
            }
        }
        playbackRegisteredJob?.cancel()
        playbackRegisteredJob = viewModelScope.launch(Dispatchers.IO) {
            playerConnection.service.playbackRegistered.collect { songId ->
                Timber.tag(TAG).i(
                    "[HistorySync] playbackRegistered received for song=%s — scheduling remote refresh in 3.5s",
                    songId
                )
                // Give YouTube ~3.5 s to propagate the registration before querying.
                // A shorter delay (e.g., 1.5s) frequently queries before YouTube's DB updates.
                delay(3500)
                fetchRemoteHistory()
            }
        }
    }
}

@Immutable
sealed interface ForceSyncState {
    data object Idle : ForceSyncState

    data class Syncing(
        val drainingOffline: Boolean,
        val current: Int,
        val total: Int,
        val currentSongTitle: String?,
    ) : ForceSyncState

    data class Completed(
        val syncedOfflineCount: Int,
        val syncedMissingCount: Int,
        val failedCount: Int,
    ) : ForceSyncState

    data object NotLoggedIn : ForceSyncState
    data object PausedInPrivacy : ForceSyncState

    data class Failed(
        val syncedOfflineCount: Int,
        val message: String?,
    ) : ForceSyncState
}

/**
 * Flat item types for HistoryScreen LazyColumn.
 * Precomputed in the ViewModel on a background thread, consumed as a single
 * `items {}` block in the screen — eliminates the `forEach` anti-pattern.
 */
@Stable
sealed class FlatHistoryItem {
    /** Section date header for local history. */
    data class LocalHeader(val dateAgo: DateAgo, val count: Int) : FlatHistoryItem()

    /** A single local history song row. */
    data class LocalSong(
        val event: com.music.vivi.db.entities.EventWithSong,
        val index: Int,
        val sectionSize: Int,
        val dateAgo: DateAgo,
    ) : FlatHistoryItem()

    /** Section title header for remote history. */
    data class RemoteHeader(
        val title: String,
        val count: Int,
        val sectionIndex: Int = 0,
    ) : FlatHistoryItem()

    /** A single remote history song row. */
    data class RemoteSong(
        val song: com.music.innertube.models.SongItem,
        val index: Int,
        val sectionSize: Int,
        val sectionTitle: String,
        val sectionIndex: Int = 0,
    ) : FlatHistoryItem()
}

@Immutable
sealed class DateAgo {
    @Immutable
    data object Today : DateAgo()

    @Immutable
    data object Yesterday : DateAgo()

    @Immutable
    data object ThisWeek : DateAgo()

    @Immutable
    data object LastWeek : DateAgo()

    @Immutable
    class Other(
        val date: LocalDate,
    ) : DateAgo() {
        override fun equals(other: Any?): Boolean {
            if (other is Other) return date == other.date
            return super.equals(other)
        }

        override fun hashCode(): Int = date.hashCode()

        override fun toString(): String = "Other($date)"
    }
}
