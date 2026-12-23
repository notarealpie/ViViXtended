/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.music.vivi.R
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
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

class WrappedAudioService(
    private val context: Context,
) {
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val uriCache = ConcurrentHashMap<String, Uri>()
    private var player: ExoPlayer? = null
    private var playbackJob: Job? = null
    private var progressJob: Job? = null
    private var currentTrackId: String? = null
    private var isPausedExternally = false

    private val _isMuted = MutableStateFlow(true)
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

    private suspend fun ensurePlayer(): ExoPlayer = withContext(Dispatchers.Main.immediate) {
        player ?: ExoPlayer.Builder(context.applicationContext).build().apply {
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
        val targetId = songId ?: FALLBACK_ID
        if (currentTrackId == targetId) {
            if (!isPausedExternally && player?.isPlaying == false) {
                player?.play()
            }
            return
        }
        currentTrackId = targetId
        playbackJob?.cancel()
        playbackJob = scope.launch {
            try {
                val uri = resolveUri(songId)
                val exo = ensurePlayer()
                val mediaItem = MediaItem.Builder()
                    .setUri(uri)
                    .setMediaId(targetId)
                    .build()
                pendingPreviewSeek = songId != null && !uri.scheme.equals("android.resource", ignoreCase = true)
                exo.setMediaItem(mediaItem)
                exo.prepare()
                exo.volume = if (_isMuted.value) 0f else 1f
                if (!isPausedExternally) {
                    exo.play()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag("WrappedAudioService").w(e, "Failed to play Wrapped track $targetId")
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
        uriCache.clear()
        player?.release()
        player = null
        currentTrackId = null
        _isPlayingPreview.value = false
        _previewProgress.value = 0f
    }

    private suspend fun resolveUri(songId: String?): Uri {
        val fallback = "android.resource://${context.packageName}/${R.raw.wrapped_theme}".toUri()
        if (songId.isNullOrBlank()) return fallback
        uriCache[songId]?.let { return it }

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
                fallback
            } else {
                url.toUri().also { uriCache[songId] = it }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag("WrappedAudioService").w(e, "Failed to resolve stream for $songId")
            fallback
        }
    }

    private companion object {
        const val FALLBACK_ID = "wrapped_fallback"
        const val PREVIEW_START_MS = 30_000L
        const val PREVIEW_MIN_DURATION_MS = 45_000L
    }
}
