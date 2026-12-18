/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.player

import android.app.Activity
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.SystemClock
import android.view.TextureView
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.ui.AspectRatioFrameLayout
import coil3.compose.AsyncImage
import com.music.vivi.R
import com.music.vivi.constants.SliderStyle
import com.music.vivi.models.MediaMetadata
import com.music.vivi.ui.component.ExpressiveWavySlider
import com.music.vivi.ui.component.PlayerSliderTrack
import com.music.vivi.ui.component.ScaledDefaultSliderTrack
import com.music.vivi.ui.component.SquigglySlider
import com.music.vivi.ui.component.ThinSlider
import com.music.vivi.ui.component.WavySlider
import com.music.vivi.ui.component.scaledSlimSliderHeight
import com.music.vivi.ui.component.scaledThinSliderHeight
import com.music.vivi.ui.component.scaledWavySliderStrokeWidth
import com.music.vivi.ui.component.scaledWavySliderThumbRadius
import com.music.vivi.ui.utils.rememberReducedMotion
import com.music.vivi.utils.InnerTubeXPlayer
import com.music.vivi.utils.MediaFormatMode
import com.music.vivi.utils.ResolvedVideoStream
import com.music.vivi.utils.SabrVideoDataSource
import com.music.vivi.utils.SabrVideoInputStream
import com.music.vivi.utils.VideoStreamResolver
import com.music.vivi.utils.makeTimeString
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import okhttp3.OkHttpClient
import timber.log.Timber
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

internal const val VIDEO_SYNC_DRIFT_DEADBAND_MS = 220L
internal const val VIDEO_SYNC_SPEED_NUDGE_THRESHOLD_MS = 350L
internal const val VIDEO_SYNC_SPEED_STRONG_THRESHOLD_MS = 900L
internal const val VIDEO_SYNC_HARD_SEEK_THRESHOLD_MS = 1_800L
internal const val VIDEO_SYNC_LARGE_JUMP_THRESHOLD_MS = 4_000L
internal const val VIDEO_SYNC_SEEK_COOLDOWN_MS = 2_500L
internal const val VIDEO_SYNC_LARGE_JUMP_COOLDOWN_MS = 450L

internal sealed interface VideoSyncAction {
    data object None : VideoSyncAction
    data class SetPlaybackSpeed(val speed: Float) : VideoSyncAction
    data class SeekTo(val positionMs: Long) : VideoSyncAction
}

internal fun computeVideoSyncAction(
    audioPositionMs: Long,
    videoPositionMs: Long,
    videoDurationMs: Long,
    isVideoReady: Boolean,
    isVideoBuffering: Boolean,
    isVideoPlaying: Boolean,
    currentPlaybackSpeed: Float,
    msSinceLastSeek: Long,
    basePlaybackSpeed: Float = 1f,
): VideoSyncAction {
    val safeBaseSpeed = basePlaybackSpeed.coerceIn(0.25f, 3f)
    if (!isVideoReady || isVideoBuffering || !isVideoPlaying) {
        return if (abs(currentPlaybackSpeed - safeBaseSpeed) > 0.01f) {
            VideoSyncAction.SetPlaybackSpeed(safeBaseSpeed)
        } else {
            VideoSyncAction.None
        }
    }

    val safeAudioPos = audioPositionMs.coerceAtLeast(0L)
    if (videoDurationMs > 0L && safeAudioPos >= videoDurationMs) {
        return if (abs(currentPlaybackSpeed - safeBaseSpeed) > 0.01f) {
            VideoSyncAction.SetPlaybackSpeed(safeBaseSpeed)
        } else {
            VideoSyncAction.None
        }
    }

    val driftMs = safeAudioPos - videoPositionMs.coerceAtLeast(0L)
    val absDrift = abs(driftMs)

    if ((absDrift >= VIDEO_SYNC_LARGE_JUMP_THRESHOLD_MS && msSinceLastSeek >= VIDEO_SYNC_LARGE_JUMP_COOLDOWN_MS) ||
        (absDrift >= VIDEO_SYNC_HARD_SEEK_THRESHOLD_MS && msSinceLastSeek >= VIDEO_SYNC_SEEK_COOLDOWN_MS)
    ) {
        return VideoSyncAction.SeekTo(safeAudioPos)
    }

    if (absDrift >= VIDEO_SYNC_SPEED_NUDGE_THRESHOLD_MS) {
        val factor = when {
            driftMs > VIDEO_SYNC_SPEED_STRONG_THRESHOLD_MS -> 1.12f
            driftMs > 0L -> 1.05f
            driftMs < -VIDEO_SYNC_SPEED_STRONG_THRESHOLD_MS -> 0.88f
            else -> 0.95f
        }
        val targetSpeed = (safeBaseSpeed * factor).coerceIn(0.25f, 3f)
        return if (abs(currentPlaybackSpeed - targetSpeed) > 0.01f) {
            VideoSyncAction.SetPlaybackSpeed(targetSpeed)
        } else {
            VideoSyncAction.None
        }
    }

    if (absDrift <= VIDEO_SYNC_DRIFT_DEADBAND_MS && abs(currentPlaybackSpeed - safeBaseSpeed) > 0.01f) {
        return VideoSyncAction.SetPlaybackSpeed(safeBaseSpeed)
    }

    return VideoSyncAction.None
}

/**
 * Shared hardware-accelerated muted ExoPlayer controller shared seamlessly across
 * portrait preview and fullscreen landscape video views without tearing down the stream
 * or decoder on orientation changes.
 */
@Stable
@androidx.annotation.OptIn(UnstableApi::class)
class MusicVideoPlayerController internal constructor(
    internal val exoPlayer: ExoPlayer,
    private val activeSabrRef: AtomicReference<SabrVideoInputStream?>,
) {
    internal var activeStream by mutableStateOf<ResolvedVideoStream?>(null)
    var isVideoReady by mutableStateOf(false)
        internal set
    var isVideoBuffering by mutableStateOf(false)
        internal set
    var videoAspectRatio by mutableFloatStateOf(0f)
        internal set

    internal var lastSyncSeekElapsedMs by mutableLongStateOf(0L)
    private var activeSurfaceToken: String? = null
    private var activeTextureView: TextureView? = null

    fun attachSurface(token: String, textureView: TextureView) {
        if (activeSurfaceToken == token && activeTextureView === textureView) return
        activeSurfaceToken = token
        activeTextureView = textureView
        exoPlayer.setVideoTextureView(textureView)
    }

    fun detachSurface(token: String, textureView: TextureView) {
        if (activeSurfaceToken == token && activeTextureView === textureView) {
            exoPlayer.clearVideoTextureView(textureView)
            activeSurfaceToken = null
            activeTextureView = null
        }
    }

    fun syncToSeek(positionMs: Long) {
        val stream = activeStream ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        val duration = exoPlayer.duration
        if (duration != C.TIME_UNSET && duration > 0L && clamped >= duration) return
        val sabrStream = activeSabrRef.get()
        if (sabrStream != null && stream.sabrBootstrap != null) {
            sabrStream.beginPlaybackSeek(clamped)
            exoPlayer.seekTo(clamped)
            sabrStream.endPlaybackSeek(clamped)
        } else {
            exoPlayer.seekTo(clamped)
        }
        if (abs(exoPlayer.playbackParameters.speed - 1f) > 0.01f) {
            exoPlayer.setPlaybackSpeed(1f)
        }
        lastSyncSeekElapsedMs = SystemClock.elapsedRealtime()
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun rememberMusicVideoPlayerController(
    stream: ResolvedVideoStream?,
    isAudioPlaying: Boolean,
    isAnySurfaceVisible: Boolean,
    audioPositionProvider: () -> Long,
    basePlaybackSpeedProvider: () -> Float = { 1f },
    onStreamError: () -> Unit,
): MusicVideoPlayerController {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleResumed by remember { mutableStateOf(true) }
    val latestStream by rememberUpdatedState(stream)
    val latestAudioPositionProvider by rememberUpdatedState(audioPositionProvider)
    val latestBasePlaybackSpeedProvider by rememberUpdatedState(basePlaybackSpeedProvider)
    val latestOnStreamError by rememberUpdatedState(onStreamError)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activeSabrRef = remember { AtomicReference<SabrVideoInputStream?>(null) }

    val dataSourceFactory = remember {
        DataSource.Factory {
            val current = latestStream
            val sabrStream = activeSabrRef.get()
            if (current?.sabrBootstrap != null && sabrStream != null) {
                SabrVideoDataSource(sabrStream)
            } else {
                BoundedRangeVideoHttpDataSource(
                    streamProvider = { latestStream },
                    httpClient = VideoStreamResolver.sharedHttpClient,
                )
            }
        }
    }

    val controller = remember {
        val extractorsFactory = ExtractorsFactory {
            arrayOf(
                FragmentedMp4Extractor(),
                MatroskaExtractor(),
                Mp4Extractor(),
            )
        }
        val mediaSourceFactory = DefaultMediaSourceFactory(context, extractorsFactory)
            .setDataSourceFactory(dataSourceFactory)
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .setTrackTypeDisabled(C.TRACK_TYPE_METADATA, true)
                .setMaxVideoSize(4096, 4096)
                .build()
        }
        val exoPlayer = ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(5_000, 30_000, 1_500, 3_000)
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()
            )
            .build()
            .apply {
                volume = 0f
                repeatMode = Player.REPEAT_MODE_OFF
            }
        MusicVideoPlayerController(exoPlayer, activeSabrRef)
    }

    val shouldPlayVideo = isAudioPlaying && isAnySurfaceVisible && isLifecycleResumed && stream != null

    DisposableEffect(controller) {
        val exoPlayer = controller.exoPlayer
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    controller.videoAspectRatio =
                        (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height
                }
            }

            override fun onRenderedFirstFrame() {
                controller.isVideoReady = true
                controller.isVideoBuffering = false
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                controller.isVideoBuffering = playbackState == Player.STATE_BUFFERING
            }

            override fun onPlayerError(error: PlaybackException) {
                Timber.tag("MusicVideoSurface").w(error, "Video ExoPlayer error")
                controller.isVideoBuffering = false
                latestOnStreamError()
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            // Unblock any suspended SABR read before tearing down ExoPlayer's loader threads.
            activeSabrRef.getAndSet(null)?.close()
            exoPlayer.release()
        }
    }

    LaunchedEffect(stream, isAnySurfaceVisible, isLifecycleResumed) {
        val exoPlayer = controller.exoPlayer
        controller.activeStream = stream
        if (stream == null || stream.url.isBlank() || !isAnySurfaceVisible || !isLifecycleResumed) {
            controller.isVideoReady = false
            controller.isVideoBuffering = false
            controller.videoAspectRatio = 0f
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            activeSabrRef.getAndSet(null)?.close()
            return@LaunchedEffect
        }

        controller.isVideoReady = false
        controller.isVideoBuffering = true
        controller.videoAspectRatio = 0f
        exoPlayer.setPlaybackSpeed(1f)
        controller.lastSyncSeekElapsedMs = SystemClock.elapsedRealtime()

        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        activeSabrRef.getAndSet(null)?.close()

        val startPosMs = latestAudioPositionProvider().coerceAtLeast(0L)
        val bootstrap = stream.sabrBootstrap
        if (bootstrap != null) {
            val newSabr = SabrVideoInputStream(
                mediaSize = stream.contentLengthBytes ?: bootstrap.selectedVideoContentLengthBytes,
                streamFactory = { initialTimeMs, positionProvider ->
                    InnerTubeXPlayer.openSabrVideoChunks(
                        bootstrap = bootstrap,
                        initialPlayerTimeMs = initialTimeMs,
                        playbackPositionMs = positionProvider,
                    )
                },
                seekPrerollMs = SabrVideoInputStream.VIDEO_SEEK_PREROLL_MS,
                initialPlayerTimeMs = startPosMs,
                tempDirectory = context.cacheDir,
            )
            activeSabrRef.set(newSabr)
        }

        val mediaItem = MediaItem.Builder()
            .setUri(stream.url)
            .apply {
                if (bootstrap == null && (
                        stream.isHls ||
                            stream.mimeType.contains("mpegurl", ignoreCase = true) ||
                            stream.url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
                        )
                ) {
                    setMimeType(MimeTypes.APPLICATION_M3U8)
                }
            }
            .build()
        exoPlayer.setMediaItem(mediaItem, startPosMs)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = shouldPlayVideo
    }

    LaunchedEffect(shouldPlayVideo) {
        val exoPlayer = controller.exoPlayer
        if (!shouldPlayVideo && abs(exoPlayer.playbackParameters.speed - 1f) > 0.01f) {
            exoPlayer.setPlaybackSpeed(1f)
        }
        exoPlayer.playWhenReady = shouldPlayVideo
        if (shouldPlayVideo &&
            exoPlayer.playbackState == Player.STATE_READY &&
            controller.isVideoReady &&
            !controller.isVideoBuffering
        ) {
            val targetPos = latestAudioPositionProvider().coerceAtLeast(0L)
            activeSabrRef.get()?.updatePlaybackPosition(targetPos)
            if (abs(exoPlayer.currentPosition - targetPos) >= VIDEO_SYNC_HARD_SEEK_THRESHOLD_MS) {
                controller.syncToSeek(targetPos)
            }
        }
    }

    LaunchedEffect(stream, isAnySurfaceVisible, isLifecycleResumed) {
        if (stream == null || !isAnySurfaceVisible || !isLifecycleResumed) return@LaunchedEffect
        val exoPlayer = controller.exoPlayer
        while (isActive) {
            delay(300L)
            val audioPos = latestAudioPositionProvider().coerceAtLeast(0L)
            activeSabrRef.get()?.updatePlaybackPosition(audioPos)

            val nowElapsed = SystemClock.elapsedRealtime()
            val action = computeVideoSyncAction(
                audioPositionMs = audioPos,
                videoPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                videoDurationMs = exoPlayer.duration,
                isVideoReady = controller.isVideoReady && exoPlayer.playbackState == Player.STATE_READY,
                isVideoBuffering = controller.isVideoBuffering,
                isVideoPlaying = exoPlayer.isPlaying,
                currentPlaybackSpeed = exoPlayer.playbackParameters.speed,
                msSinceLastSeek = nowElapsed - controller.lastSyncSeekElapsedMs,
                basePlaybackSpeed = latestBasePlaybackSpeedProvider(),
            )
            when (action) {
                VideoSyncAction.None -> Unit
                is VideoSyncAction.SetPlaybackSpeed -> exoPlayer.setPlaybackSpeed(action.speed)
                is VideoSyncAction.SeekTo -> controller.syncToSeek(action.positionMs)
            }
        }
    }

    return controller
}

/**
 * Hardware-accelerated video surface backed by a shared [MusicVideoPlayerController].
 * Attaches its [TextureView] dynamically while visible so orientation transitions stay glitch-free.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun MusicVideoSurface(
    controller: MusicVideoPlayerController,
    surfaceToken: String,
    fallbackArtworkUrl: String?,
    isSurfaceVisible: Boolean,
    resizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT,
    isLoadingStream: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val motionScheme = MaterialTheme.motionScheme
    val reducedMotion = rememberReducedMotion()

    val textureView = remember {
        TextureView(context).apply {
            layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
            isClickable = false
            isFocusable = false
            isFocusableInTouchMode = false
        }
    }

    val aspectRatioFrameLayout = remember {
        AspectRatioFrameLayout(context).apply {
            this.resizeMode = resizeMode
            setBackgroundColor(AndroidColor.BLACK)
            isEnabled = false
            isClickable = false
            isFocusable = false
        }
    }

    LaunchedEffect(controller.exoPlayer, resizeMode) {
        controller.exoPlayer.videoScalingMode = if (resizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT) {
            C.VIDEO_SCALING_MODE_SCALE_TO_FIT
        } else {
            C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
        }
    }

    DisposableEffect(controller, surfaceToken, isSurfaceVisible, textureView) {
        if (isSurfaceVisible) {
            controller.attachSurface(surfaceToken, textureView)
        }
        onDispose {
            controller.detachSurface(surfaceToken, textureView)
        }
    }

    val videoAlpha by animateFloatAsState(
        targetValue = if (controller.isVideoReady) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "musicVideoAlpha",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.background(Color.Black),
    ) {
        if (!fallbackArtworkUrl.isNullOrBlank()) {
            key(fallbackArtworkUrl) {
                AsyncImage(
                    model = fallbackArtworkUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(1f - videoAlpha * 0.85f),
                )
            }
        }

        AndroidView(
            factory = {
                aspectRatioFrameLayout.apply {
                    if (textureView.parent !== this) {
                        (textureView.parent as? ViewGroup)?.removeView(textureView)
                        removeAllViews()
                        addView(textureView)
                    }
                    if (controller.videoAspectRatio > 0f) {
                        setAspectRatio(controller.videoAspectRatio)
                    }
                }
            },
            update = { layout ->
                layout.resizeMode = resizeMode
                val ratio = controller.videoAspectRatio
                if (ratio > 0f) {
                    layout.setAspectRatio(ratio)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .alpha(videoAlpha),
        )

        val showLoadingIndicator =
            isLoadingStream || (controller.activeStream != null && (!controller.isVideoReady || controller.isVideoBuffering))
        val loadingLabel = stringResource(R.string.video_quality_loading)
        AnimatedVisibility(
            visible = showLoadingIndicator,
            enter = fadeIn(motionScheme.fastEffectsSpec()),
            exit = fadeOut(motionScheme.fastEffectsSpec()),
            modifier = Modifier
                .align(Alignment.Center)
                .testTag("music_video_loading_indicator"),
        ) {
            if (reducedMotion) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = MaterialShapes.Cookie9Sided.toShape(),
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = loadingLabel },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_music_video),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            } else {
                ContainedLoadingIndicator(
                    modifier = Modifier.semantics { contentDescription = loadingLabel },
                )
            }
        }
    }
}

/**
 * HTTP [DataSource] that splits open-ended requests into bounded byte-range requests
 * whenever the selected stream requires chunked ranges (e.g. iOS / Android VR CDN URLs)
 * to prevent HTTP 403 rejections while seamlessly serving arbitrary seeks.
 */
@androidx.annotation.OptIn(UnstableApi::class)
private class BoundedRangeVideoHttpDataSource(
    private val streamProvider: () -> ResolvedVideoStream?,
    private val httpClient: OkHttpClient,
) : BaseDataSource(/* isNetwork = */ true) {

    private var innerSource: HttpDataSource? = null
    private var outerSpec: DataSpec? = null
    private var boundedMode = false
    private var chunkSizeBytes = DEFAULT_CHUNK_BYTES
    private var requestHeaders: Map<String, String> = emptyMap()
    private var currentPosition = 0L
    private var remainingRequested = C.LENGTH_UNSET.toLong()
    private var totalContentLength = C.LENGTH_UNSET.toLong()
    private var chunkRemaining = 0L
    private var chunkOpen = false

    override fun open(dataSpec: DataSpec): Long {
        outerSpec = dataSpec
        val activeStream = streamProvider()
        requestHeaders = activeStream?.headers.orEmpty()
        boundedMode = activeStream != null &&
            !activeStream.isHls &&
            (activeStream.requireBoundedRange || activeStream.useRangeChunks)
        chunkSizeBytes = activeStream?.rangeChunkSizeBytes
            ?.takeIf { it > 0L }
            ?.coerceIn(256L * 1024L, 1024L * 1024L)
            ?: DEFAULT_CHUNK_BYTES
        currentPosition = dataSpec.position
        remainingRequested = dataSpec.length
        totalContentLength = activeStream?.contentLengthBytes?.takeIf { it > 0L } ?: C.LENGTH_UNSET.toLong()
        chunkRemaining = 0L
        chunkOpen = false

        transferInitializing(dataSpec)

        if (!boundedMode) {
            val delegate = createDelegate().also { innerSource = it }
            val specWithHeaders = applyHeaders(dataSpec, dataSpec.position, dataSpec.length)
            val opened = delegate.open(specWithHeaders)
            chunkOpen = true
            transferStarted(dataSpec)
            return opened
        }

        val hasFirstChunk = openNextChunk()
        transferStarted(dataSpec)
        if (!hasFirstChunk) return 0L
        if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            return if (totalContentLength != C.LENGTH_UNSET.toLong()) {
                minOf(dataSpec.length, (totalContentLength - dataSpec.position).coerceAtLeast(0L))
            } else {
                dataSpec.length
            }
        }
        return if (totalContentLength != C.LENGTH_UNSET.toLong()) {
            (totalContentLength - dataSpec.position).coerceAtLeast(0L)
        } else {
            C.LENGTH_UNSET.toLong()
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (!boundedMode) {
            val read = innerSource?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
            if (read > 0) bytesTransferred(read)
            return read
        }

        if (remainingRequested == 0L) return C.RESULT_END_OF_INPUT

        while (true) {
            if (!chunkOpen || chunkRemaining == 0L) {
                closeInnerChunk()
                if (!openNextChunk()) return C.RESULT_END_OF_INPUT
            }

            val maxToRead = buildList {
                add(length.toLong())
                if (chunkRemaining > 0L) add(chunkRemaining)
                if (remainingRequested > 0L) add(remainingRequested)
            }.min().toInt()
            if (maxToRead <= 0) return C.RESULT_END_OF_INPUT

            val read = innerSource?.read(buffer, offset, maxToRead) ?: C.RESULT_END_OF_INPUT
            if (read == C.RESULT_END_OF_INPUT) {
                closeInnerChunk()
                if (totalContentLength != C.LENGTH_UNSET.toLong() && currentPosition < totalContentLength) {
                    continue
                }
                return C.RESULT_END_OF_INPUT
            }

            currentPosition += read
            if (chunkRemaining > 0L) {
                chunkRemaining = (chunkRemaining - read).coerceAtLeast(0L)
            }
            if (remainingRequested > 0L) {
                remainingRequested = (remainingRequested - read).coerceAtLeast(0L)
            }
            bytesTransferred(read)
            return read
        }
    }

    override fun getUri(): Uri? = innerSource?.uri ?: outerSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = innerSource?.responseHeaders ?: emptyMap()

    override fun close() {
        val wasStarted = outerSpec != null
        outerSpec = null
        closeInnerChunk()
        innerSource = null
        if (wasStarted) {
            transferEnded()
        }
    }

    private fun openNextChunk(): Boolean {
        val base = outerSpec ?: return false
        if (remainingRequested == 0L) return false
        if (totalContentLength != C.LENGTH_UNSET.toLong() && currentPosition >= totalContentLength) return false

        var desired = if (remainingRequested == C.LENGTH_UNSET.toLong()) {
            chunkSizeBytes
        } else {
            minOf(remainingRequested, chunkSizeBytes)
        }
        if (totalContentLength != C.LENGTH_UNSET.toLong()) {
            desired = minOf(desired, totalContentLength - currentPosition)
        }
        if (desired <= 0L) return false

        val delegate = innerSource ?: createDelegate().also { innerSource = it }
        val chunkSpec = applyHeaders(base, currentPosition, desired)
        val opened = try {
            delegate.open(chunkSpec)
        } catch (e: HttpDataSource.InvalidResponseCodeException) {
            if (e.responseCode == 416) return false
            throw e
        }

        if (totalContentLength == C.LENGTH_UNSET.toLong()) {
            val contentRange = delegate.responseHeaders["Content-Range"]?.firstOrNull()
                ?: delegate.responseHeaders["content-range"]?.firstOrNull()
            val parsedTotal = contentRange?.substringAfter('/')?.trim()?.toLongOrNull()
            if (parsedTotal != null && parsedTotal > 0L) {
                totalContentLength = parsedTotal
            }
        }

        chunkOpen = true
        chunkRemaining = when {
            opened != C.LENGTH_UNSET.toLong() -> opened
            else -> desired
        }
        if (opened != C.LENGTH_UNSET.toLong() && opened < desired && totalContentLength == C.LENGTH_UNSET.toLong()) {
            totalContentLength = currentPosition + opened
        }
        return true
    }

    private fun closeInnerChunk() {
        if (chunkOpen) {
            runCatching { innerSource?.close() }
            chunkOpen = false
        }
        chunkRemaining = 0L
    }

    private fun applyHeaders(spec: DataSpec, position: Long, length: Long): DataSpec {
        val combined = buildMap<String, String> {
            putAll(spec.httpRequestHeaders)
            putAll(requestHeaders)
        }
        return spec.buildUpon()
            .setPosition(position)
            .setLength(length)
            .setHttpRequestHeaders(combined)
            .build()
    }

    private fun createDelegate(): HttpDataSource =
        OkHttpDataSource.Factory(httpClient)
            .apply {
                requestHeaders["User-Agent"]?.let { setUserAgent(it) }
                if (requestHeaders.isNotEmpty()) {
                    setDefaultRequestProperties(requestHeaders)
                }
            }
            .createDataSource()

    private companion object {
        private const val DEFAULT_CHUNK_BYTES = 512L * 1024L
    }
}

/**
 * Immersive Material 3 Expressive Fullscreen Landscape Video Player.
 *
 * Features:
 * - Pinch-to-zoom AND overlay Fit / Fill toggle button.
 * - Double-tap left/right for ±10s seek with visual feedback.
 * - Auto-hiding M3E overlay with title/artist, centered expanding Song/Video switch,
 *   Fit/Fill button, Three-Dot Menu button, morphing Play/Pause + Skip controls,
 *   the EXACT selected M3E progress slider style + thickness, and Exit Fullscreen button.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FullscreenLandscapeVideoPlayer(
    controller: MusicVideoPlayerController,
    mediaMetadata: MediaMetadata,
    activeStream: ResolvedVideoStream?,
    isLoadingStream: Boolean,
    isFillMode: Boolean,
    onSetFillMode: (Boolean) -> Unit,
    currentMode: MediaFormatMode,
    loadingMode: MediaFormatMode?,
    onSelectMode: (MediaFormatMode) -> Unit,
    onLongPressMode: (MediaFormatMode) -> Unit,
    isPlaying: Boolean,
    canSkipPrevious: Boolean,
    canSkipNext: Boolean,
    isListenTogetherGuest: Boolean,
    position: Long,
    duration: Long,
    sliderPosition: Long?,
    onSliderPositionChange: (Long?) -> Unit,
    onSeekTo: (Long) -> Unit,
    sliderStyle: SliderStyle,
    squigglySlider: Boolean,
    sliderThickness: Float,
    accentContainerColor: Color,
    accentContentColor: Color,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenMoreMenu: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val motionScheme = MaterialTheme.motionScheme
    val reducedMotion = rememberReducedMotion()

    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }
    var feedbackBadgeText by remember { mutableStateOf<String?>(null) }
    var feedbackTick by remember { mutableIntStateOf(0) }

    val fitLabel = stringResource(R.string.video_fit_screen)
    val fillLabel = stringResource(R.string.video_fill_screen)
    val seekBackLabel = stringResource(R.string.video_seek_back_10s)
    val seekForwardLabel = stringResource(R.string.video_seek_forward_10s)

    BackHandler(onBack = onExitFullscreen)

    // Hide both status and navigation bars immersively while fullscreen video is open
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Auto-hide controls after 3.5s while playing (never while paused or scrubbing)
    LaunchedEffect(controlsVisible, isPlaying, isScrubbing, interactionTick) {
        if (controlsVisible && isPlaying && !isScrubbing) {
            delay(3500L)
            controlsVisible = false
        }
    }

    // Auto-clear transient Fit/Fill or ±10s feedback pill
    LaunchedEffect(feedbackTick) {
        if (feedbackBadgeText != null) {
            delay(1100L)
            feedbackBadgeText = null
        }
    }

    val resizeMode = if (isFillMode) {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    } else {
        AspectRatioFrameLayout.RESIZE_MODE_FIT
    }

    val latestIsFillMode by rememberUpdatedState(isFillMode)
    val latestPosition by rememberUpdatedState(position)
    val latestDuration by rememberUpdatedState(duration)
    val latestIsListenTogetherGuest by rememberUpdatedState(isListenTogetherGuest)
    val latestOnSetFillMode by rememberUpdatedState(onSetFillMode)
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("fullscreen_landscape_video_player")
            .pointerInput(Unit) {
                // Only handle multi-finger pinch zoom so 1-finger taps never lose or cancel on micro-movement.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var zoomAccumulator = 1f
                    var pastSlop = false
                    val touchSlop = viewConfiguration.touchSlop
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            val zoomChange = event.calculateZoom()
                            val centroidSize = event.calculateCentroidSize(useCurrent = false)
                            if (centroidSize > 0f && zoomChange != 1f) {
                                zoomAccumulator *= zoomChange
                                if (!pastSlop && abs(1f - zoomAccumulator) * centroidSize > touchSlop) {
                                    pastSlop = true
                                }
                                if (pastSlop) {
                                    event.changes.forEach { it.consume() }
                                    if (zoomAccumulator > 1.08f && !latestIsFillMode) {
                                        latestOnSetFillMode(true)
                                        feedbackBadgeText = fillLabel
                                        feedbackTick++
                                        zoomAccumulator = 1f
                                    } else if (zoomAccumulator < 0.92f && latestIsFillMode) {
                                        latestOnSetFillMode(false)
                                        feedbackBadgeText = fitLabel
                                        feedbackTick++
                                        zoomAccumulator = 1f
                                    }
                                }
                            }
                        } else {
                            zoomAccumulator = 1f
                            pastSlop = false
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        controlsVisible = !controlsVisible
                        interactionTick++
                    },
                    onDoubleTap = { offset ->
                        val currentDuration = latestDuration
                        if (latestIsListenTogetherGuest || currentDuration == C.TIME_UNSET || currentDuration <= 0L) {
                            controlsVisible = !controlsVisible
                            interactionTick++
                            return@detectTapGestures
                        }
                        val delta = if (offset.x < size.width / 2f) -10_000L else 10_000L
                        val nextPos = (latestPosition + delta).coerceIn(0L, currentDuration)
                        latestOnSeekTo(nextPos)
                        feedbackBadgeText = if (delta < 0) seekBackLabel else seekForwardLabel
                        feedbackTick++
                        interactionTick++
                    },
                )
            },
    ) {
        MusicVideoSurface(
            controller = controller,
            surfaceToken = "fullscreen",
            fallbackArtworkUrl = mediaMetadata.thumbnailUrl,
            isSurfaceVisible = true,
            resizeMode = resizeMode,
            isLoadingStream = isLoadingStream,
            modifier = Modifier.fillMaxSize(),
        )

        // Transient gesture feedback pill (Fit / Fill / -10s / +10s)
        AnimatedVisibility(
            visible = feedbackBadgeText != null,
            enter = fadeIn(motionScheme.fastEffectsSpec()),
            exit = fadeOut(motionScheme.fastEffectsSpec()),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 74.dp),
        ) {
            feedbackBadgeText?.let { msg ->
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }

        // Auto-hiding Material 3 Expressive overlay
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(motionScheme.fastEffectsSpec()),
            exit = fadeOut(motionScheme.defaultEffectsSpec()),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top & bottom subtle gradient scrims for crisp legibility over bright video frames
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.74f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f))
                            )
                        )
                )

                // Top Bar: Track Title/Artist | Centered Expanding Song/Video Switch | Fit/Fill + 3-Dot Menu
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxWidth(0.32f),
                    ) {
                        Text(
                            text = mediaMetadata.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val artistLine = mediaMetadata.artists.joinToString(", ") { it.name }
                        if (artistLine.isNotBlank()) {
                            Text(
                                text = artistLine,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    AudioVideoSwitchBar(
                        currentMode = currentMode,
                        loadingMode = loadingMode,
                        enabled = !isListenTogetherGuest,
                        activeContainerColor = accentContainerColor,
                        activeContentColor = accentContentColor,
                        inactiveContainerColor = Color.White.copy(alpha = 0.18f),
                        inactiveContentColor = Color.White,
                        onSelectMode = { mode ->
                            interactionTick++
                            onSelectMode(mode)
                        },
                        onLongPressMode = { mode ->
                            interactionTick++
                            onLongPressMode(mode)
                        },
                        modifier = Modifier.align(Alignment.Center),
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    ) {
                        FilledIconButton(
                            onClick = {
                                val next = !isFillMode
                                onSetFillMode(next)
                                feedbackBadgeText = if (next) fillLabel else fitLabel
                                feedbackTick++
                                interactionTick++
                            },
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color.White.copy(alpha = 0.18f),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("fullscreen_fit_fill_button"),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isFillMode) R.drawable.ic_fit_screen else R.drawable.crop
                                ),
                                contentDescription = if (isFillMode) fitLabel else fillLabel,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                interactionTick++
                                onOpenMoreMenu()
                            },
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color.White.copy(alpha = 0.18f),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("fullscreen_more_menu_button"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.more_vert),
                                contentDescription = stringResource(R.string.more_options),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                // Center Expressive Transport Controls
                Row(
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    FilledIconButton(
                        onClick = {
                            interactionTick++
                            onSkipPrevious()
                        },
                        enabled = canSkipPrevious && !isListenTogetherGuest,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.45f),
                            contentColor = Color.White,
                            disabledContainerColor = Color.Black.copy(alpha = 0.25f),
                            disabledContentColor = Color.White.copy(alpha = 0.4f),
                        ),
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("fullscreen_skip_previous_button"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.skip_previous),
                            contentDescription = stringResource(R.string.mini_player_btn_previous),
                            modifier = Modifier.size(28.dp),
                        )
                    }

                    val playCorner by animateDpAsState(
                        targetValue = if (isPlaying) 20.dp else 34.dp,
                        animationSpec = motionScheme.fastSpatialSpec(),
                        label = "fullscreenPlayCorner",
                    )
                    val playInteraction = remember { MutableInteractionSource() }
                    val isPlayPressed by playInteraction.collectIsPressedAsState()
                    val playScale by animateFloatAsState(
                        targetValue = if (!reducedMotion && isPlayPressed) 0.92f else 1f,
                        animationSpec = motionScheme.fastSpatialSpec(),
                        label = "fullscreenPlayScale",
                    )

                    FilledIconButton(
                        onClick = {
                            interactionTick++
                            onTogglePlayPause()
                        },
                        enabled = !isListenTogetherGuest,
                        interactionSource = playInteraction,
                        shape = RoundedCornerShape(playCorner),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = accentContainerColor,
                            contentColor = accentContentColor,
                        ),
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(playCorner))
                            .testTag("fullscreen_play_pause_button"),
                    ) {
                        Icon(
                            painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                            contentDescription = stringResource(R.string.mini_player_btn_play_pause),
                            modifier = Modifier
                                .size((34 * playScale).dp),
                        )
                    }

                    FilledIconButton(
                        onClick = {
                            interactionTick++
                            onSkipNext()
                        },
                        enabled = canSkipNext && !isListenTogetherGuest,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.45f),
                            contentColor = Color.White,
                            disabledContainerColor = Color.Black.copy(alpha = 0.25f),
                            disabledContentColor = Color.White.copy(alpha = 0.4f),
                        ),
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("fullscreen_skip_next_button"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.skip_next),
                            contentDescription = stringResource(R.string.mini_player_btn_next),
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                // Bottom Bar: Active M3E Progress Slider (exact user-selected style) + Timestamps + Quality Pill + Exit Fullscreen
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                ) {
                    FullscreenM3eProgressSlider(
                        style = sliderStyle,
                        squigglySlider = squigglySlider,
                        sliderThickness = sliderThickness,
                        position = sliderPosition ?: position,
                        duration = duration,
                        isPlaying = isPlaying,
                        enabled = !isListenTogetherGuest,
                        activeColor = accentContainerColor,
                        onValueChange = { next ->
                            isScrubbing = true
                            interactionTick++
                            onSliderPositionChange(next)
                        },
                        onValueChangeFinished = {
                            val target = sliderPosition
                            if (target != null && duration != C.TIME_UNSET && duration > 0L) {
                                onSeekTo(target)
                            }
                            onSliderPositionChange(null)
                            isScrubbing = false
                            interactionTick++
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(2.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = makeTimeString(sliderPosition ?: position),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                            )
                            Text(
                                text = " / ",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.6f),
                            )
                            Text(
                                text = if (duration != C.TIME_UNSET && duration > 0L) {
                                    makeTimeString(duration)
                                } else {
                                    "0:00"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (activeStream != null) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            interactionTick++
                                            onOpenQualitySheet()
                                        }
                                        .testTag("fullscreen_quality_badge_button"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.high_quality),
                                            contentDescription = stringResource(R.string.video_quality_title),
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = buildString {
                                                append(activeStream.shortLabel)
                                                activeStream.badgeText?.let { append(" $it") }
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                        )
                                    }
                                }
                            }

                            FilledIconButton(
                                onClick = onExitFullscreen,
                                shape = CircleShape,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.18f),
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("fullscreen_exit_button"),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.fullscreen_exit),
                                    contentDescription = stringResource(R.string.video_fullscreen_exit),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Renders the exact M3E progress slider style selected in Player Appearance settings
 * (`DEFAULT`, `WAVY`, `Squiggly`, `SLIM`, `EXPRESSIVE`, `THIN`) + configured thickness,
 * tuned for crisp contrast over the fullscreen video scrim.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullscreenM3eProgressSlider(
    style: SliderStyle,
    squigglySlider: Boolean,
    sliderThickness: Float,
    position: Long,
    duration: Long,
    isPlaying: Boolean,
    enabled: Boolean,
    activeColor: Color,
    onValueChange: (Long) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val maxDuration = if (duration == C.TIME_UNSET || duration <= 0L) 0f else duration.toFloat()
    val currentValue = position.toFloat().coerceIn(0f, maxDuration.coerceAtLeast(0f))
    val sliderColors = SliderDefaults.colors(
        thumbColor = activeColor,
        activeTrackColor = activeColor,
        inactiveTrackColor = Color.White.copy(alpha = 0.34f),
        activeTickColor = activeColor,
        inactiveTickColor = Color.White.copy(alpha = 0.34f),
    )

    when (style) {
        SliderStyle.DEFAULT -> {
            Slider(
                value = currentValue,
                valueRange = 0f..maxDuration,
                onValueChange = { if (enabled) onValueChange(it.toLong()) },
                onValueChangeFinished = { if (enabled) onValueChangeFinished() },
                enabled = enabled,
                colors = sliderColors,
                track = { sliderState ->
                    ScaledDefaultSliderTrack(
                        sliderState = sliderState,
                        colors = sliderColors,
                        enabled = enabled,
                        thicknessScale = sliderThickness,
                    )
                },
                modifier = modifier,
            )
        }

        SliderStyle.WAVY -> {
            if (squigglySlider) {
                SquigglySlider(
                    value = currentValue,
                    valueRange = 0f..maxDuration,
                    onValueChange = { if (enabled) onValueChange(it.toLong()) },
                    onValueChangeFinished = { if (enabled) onValueChangeFinished() },
                    colors = sliderColors,
                    isPlaying = isPlaying,
                    strokeWidth = scaledWavySliderStrokeWidth(5.dp, sliderThickness),
                    modifier = modifier,
                )
            } else {
                WavySlider(
                    value = currentValue,
                    valueRange = 0f..maxDuration,
                    onValueChange = { if (enabled) onValueChange(it.toLong()) },
                    onValueChangeFinished = { if (enabled) onValueChangeFinished() },
                    colors = sliderColors,
                    isPlaying = isPlaying,
                    strokeWidth = scaledWavySliderStrokeWidth(4.dp, sliderThickness),
                    thumbRadius = scaledWavySliderThumbRadius(sliderThickness),
                    modifier = modifier,
                )
            }
        }

        SliderStyle.SLIM -> {
            val interactionSource = remember { MutableInteractionSource() }
            val isDragged by interactionSource.collectIsDraggedAsState()
            val isPressed by interactionSource.collectIsPressedAsState()
            val trackHeight by animateDpAsState(
                targetValue = scaledSlimSliderHeight(isActive = isDragged || isPressed, scale = sliderThickness),
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "fullscreenSlimTrackHeight",
            )
            Slider(
                value = currentValue,
                valueRange = 0f..maxDuration,
                onValueChange = { if (enabled) onValueChange(it.toLong()) },
                onValueChangeFinished = { if (enabled) onValueChangeFinished() },
                enabled = enabled,
                interactionSource = interactionSource,
                thumb = { Spacer(Modifier.size(0.dp)) },
                track = { sliderState ->
                    PlayerSliderTrack(
                        sliderState = sliderState,
                        trackHeight = trackHeight,
                        colors = sliderColors,
                    )
                },
                modifier = modifier,
            )
        }

        SliderStyle.EXPRESSIVE -> {
            ExpressiveWavySlider(
                value = { currentValue },
                onValueChange = { if (enabled) onValueChange(it.toLong()) },
                onValueChangeFinished = { if (enabled) onValueChangeFinished() },
                valueRange = 0f..maxDuration,
                enabled = enabled,
                isPlaying = isPlaying,
                activeTrackColor = activeColor,
                thumbColor = activeColor,
                strokeWidth = scaledWavySliderStrokeWidth(5.dp, sliderThickness),
                thumbRadius = scaledWavySliderThumbRadius(sliderThickness),
                modifier = modifier,
            )
        }

        SliderStyle.THIN -> {
            ThinSlider(
                value = currentValue,
                valueRange = 0f..maxDuration,
                onValueChange = { if (enabled) onValueChange(it.toLong()) },
                onValueChangeFinished = { if (enabled) onValueChangeFinished() },
                enabled = enabled,
                colors = sliderColors,
                idleHeight = scaledThinSliderHeight(isActive = false, scale = sliderThickness),
                activeHeight = scaledThinSliderHeight(isActive = true, scale = sliderThickness),
                modifier = modifier,
            )
        }
    }
}
