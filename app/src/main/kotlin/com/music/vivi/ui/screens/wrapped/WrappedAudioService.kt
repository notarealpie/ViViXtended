/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped

import android.content.Context
import android.net.ConnectivityManager
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.music.innertube.SmartDns
import com.music.innertube.YouTube
import com.music.innertube.models.IpVersion
import com.music.vivi.constants.AudioQuality
import com.music.vivi.constants.AudioQualityKey
import com.music.vivi.utils.YTPlayerUtils
import com.music.vivi.utils.dataStore
import com.music.vivi.utils.getAsync
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import timber.log.Timber
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap

@androidx.annotation.OptIn(UnstableApi::class)
class WrappedAudioService(
    private val context: Context,
) {
    private data class ResolvedStream(
        val url: String,
        val expiresAtMs: Long,
        val requestHeaders: Map<String, String>,
        val requireBoundedRange: Boolean = false,
        val rangeChunkSizeBytes: Long = 0L,
        val useRangeChunks: Boolean = false,
    )

    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val streamCache = ConcurrentHashMap<String, ResolvedStream>()
    private val retriedTracks = ConcurrentHashMap.newKeySet<String>()
    private var player: ExoPlayer? = null
    private var playbackJob: Job? = null
    private var progressJob: Job? = null
    private var currentTrackId: String? = null
    private var isPausedExternally = false

    private val _isMuted = MutableStateFlow(false)
    val isMuted = _isMuted.asStateFlow()

    private val _isPlayingPreview = MutableStateFlow(false)
    val isPlayingPreview = _isPlayingPreview.asStateFlow()

    private val _previewProgress = MutableStateFlow(0f)
    val previewProgress = _previewProgress.asStateFlow()

    private var pendingPreviewSeek = false

    private fun startProgressUpdates() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                val exo = player
                if (exo != null && exo.isPlaying && !_isMuted.value) {
                    val dur = exo.duration
                    _previewProgress.value = if (dur > 0L) {
                        (exo.currentPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                }
                delay(120L)
            }
        }
    }

    private fun stopProgressUpdates() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun DataSpec.withResolvedStream(stream: ResolvedStream): DataSpec {
        val combinedHeaders = if (stream.requestHeaders.isNotEmpty()) {
            httpRequestHeaders + stream.requestHeaders
        } else {
            httpRequestHeaders
        }
        val resolved = withUri(stream.url.toUri())
            .buildUpon()
            .setHttpRequestHeaders(combinedHeaders)
            .build()
        if ((!stream.requireBoundedRange && !stream.useRangeChunks) || stream.rangeChunkSizeBytes <= 0L) {
            return resolved
        }
        val boundedLength = if (length == C.LENGTH_UNSET.toLong()) {
            stream.rangeChunkSizeBytes
        } else {
            minOf(length, stream.rangeChunkSizeBytes)
        }
        return resolved.subrange(0, boundedLength)
    }

    private fun createMediaSourceFactory(): DefaultMediaSourceFactory {
        val okHttpClient = OkHttpClient.Builder()
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> {
                    val addresses = Dns.SYSTEM.lookup(hostname)
                    return when (YouTube.ipVersion) {
                        IpVersion.IPV4 -> addresses.filterIsInstance<Inet4Address>().ifEmpty { addresses }
                        IpVersion.IPV6 -> addresses.filterIsInstance<Inet6Address>().ifEmpty { addresses }
                        IpVersion.AUTO -> SmartDns.resolveAuto(hostname, addresses)
                    }
                }
            })
            .proxy(YouTube.proxy)
            .proxyAuthenticator { _, response ->
                YouTube.proxyAuth?.let { auth ->
                    response.request.newBuilder()
                        .header("Proxy-Authorization", auth)
                        .build()
                } ?: response.request
            }
            .build()

        val upstreamFactory = DefaultDataSource.Factory(
            context.applicationContext,
            OkHttpDataSource.Factory(okHttpClient),
        )
        val resolvingFactory = ResolvingDataSource.Factory(upstreamFactory) { dataSpec ->
            val scheme = dataSpec.uri.scheme
            if (scheme != "http" && scheme != "https") return@Factory dataSpec
            val stream = dataSpec.key?.let(streamCache::get) ?: return@Factory dataSpec
            dataSpec.withResolvedStream(stream)
        }
        return DefaultMediaSourceFactory(resolvingFactory)
    }

    private suspend fun ensurePlayer(): ExoPlayer = withContext(Dispatchers.Main.immediate) {
        player ?: ExoPlayer.Builder(context.applicationContext)
            .setMediaSourceFactory(createMediaSourceFactory())
            .build()
            .apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .setUsage(C.USAGE_MEDIA)
                        .build(),
                    /* handleAudioFocus = */ true,
                )
                repeatMode = Player.REPEAT_MODE_ONE
                volume = if (_isMuted.value) 0f else 1f
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY && pendingPreviewSeek) {
                            pendingPreviewSeek = false
                            val targetMs = if (duration > PREVIEW_MIN_DURATION_MS) PREVIEW_START_MS else 0L
                            if (targetMs > 0L) seekTo(targetMs)
                        }
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        val active = isPlaying && !_isMuted.value
                        _isPlayingPreview.value = active
                        if (active) startProgressUpdates() else stopProgressUpdates()
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        Timber.tag("WrappedAudioService").w(error, "Wrapped audio playback error")
                        val failedId = currentTrackId ?: return
                        streamCache.remove(failedId)
                        pendingPreviewSeek = false
                        _isPlayingPreview.value = false
                        stopProgressUpdates()
                        if (retriedTracks.add(failedId)) {
                            loadAndPlay(failedId, forceRefresh = true)
                        } else {
                            currentTrackId = null
                        }
                    }
                })
            }.also { player = it }
    }

    fun toggleMute(): Boolean {
        val nextMuted = !_isMuted.value
        _isMuted.value = nextMuted
        scope.launch {
            player?.volume = if (nextMuted) 0f else 1f
            val active = !nextMuted && player?.isPlaying == true
            _isPlayingPreview.value = active
            if (active) startProgressUpdates() else stopProgressUpdates()
        }
        return nextMuted
    }

    fun playTrack(songId: String?) {
        if (songId.isNullOrBlank()) {
            playbackJob?.cancel()
            currentTrackId = null
            pendingPreviewSeek = false
            player?.stop()
            _isPlayingPreview.value = false
            stopProgressUpdates()
            return
        }
        if (currentTrackId == songId) {
            val exo = player
            if (!isPausedExternally) {
                if ((exo == null && playbackJob?.isActive != true) || exo?.playbackState == Player.STATE_IDLE) {
                    loadAndPlay(songId, forceRefresh = false)
                } else if (exo?.isPlaying == false) {
                    exo.play()
                }
            }
            return
        }
        currentTrackId = songId
        loadAndPlay(songId, forceRefresh = false)
    }

    private fun loadAndPlay(songId: String, forceRefresh: Boolean) {
        playbackJob?.cancel()
        playbackJob = scope.launch {
            try {
                val stream = resolveStream(songId, forceRefresh)
                if (stream == null) {
                    currentTrackId = null
                    pendingPreviewSeek = false
                    player?.stop()
                    _isPlayingPreview.value = false
                    stopProgressUpdates()
                    return@launch
                }
                val exo = ensurePlayer()
                val mediaItem = MediaItem.Builder()
                    .setUri(stream.url.toUri())
                    .setMediaId(songId)
                    .setCustomCacheKey(songId)
                    .build()
                pendingPreviewSeek = true
                exo.setMediaItem(mediaItem)
                exo.prepare()
                exo.volume = if (_isMuted.value) 0f else 1f
                if (!isPausedExternally) {
                    exo.play()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag("WrappedAudioService").w(e, "Failed to play Wrapped track $songId")
            }
        }
    }

    fun setPaused(paused: Boolean) {
        isPausedExternally = paused
        if (paused) {
            player?.pause()
            _isPlayingPreview.value = false
            stopProgressUpdates()
        } else if (!_isMuted.value) {
            player?.play()
        }
    }

    fun release() {
        stopProgressUpdates()
        playbackJob?.cancel()
        scope.cancel()
        streamCache.clear()
        retriedTracks.clear()
        player?.release()
        player = null
        currentTrackId = null
        pendingPreviewSeek = false
        _isPlayingPreview.value = false
        _previewProgress.value = 0f
    }

    private suspend fun resolveStream(songId: String, forceRefresh: Boolean): ResolvedStream? {
        if (!forceRefresh) {
            streamCache[songId]?.takeIf { it.expiresAtMs > System.currentTimeMillis() }?.let { return it }
        }

        return try {
            val quality = withContext(Dispatchers.IO) {
                val stored = context.dataStore.getAsync(AudioQualityKey)
                AudioQuality.entries.firstOrNull { it.name == stored } ?: AudioQuality.AUTO
            }
            val playbackData = withContext(Dispatchers.IO) {
                YTPlayerUtils.playerResponseForPlayback(
                    videoId = songId,
                    audioQuality = quality,
                    connectivityManager = connectivityManager,
                    context = context.applicationContext,
                ).getOrNull()
            }
            val url = playbackData?.streamUrl
            if (url.isNullOrBlank()) {
                Timber.tag("WrappedAudioService").w("No stream URL resolved for $songId")
                null
            } else {
                ResolvedStream(
                    url = url,
                    expiresAtMs = System.currentTimeMillis() + (playbackData.streamExpiresInSeconds * 1000L),
                    requestHeaders = playbackData.streamHeaders,
                    requireBoundedRange = playbackData.requireBoundedRange,
                    rangeChunkSizeBytes = playbackData.rangeChunkSizeBytes,
                    useRangeChunks = playbackData.useRangeChunks,
                ).also { streamCache[songId] = it }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag("WrappedAudioService").w(e, "Failed to resolve stream for $songId")
            null
        }
    }

    private companion object {
        const val PREVIEW_START_MS = 30_000L
        const val PREVIEW_MIN_DURATION_MS = 45_000L
    }
}
