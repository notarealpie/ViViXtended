/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.music.vivi.utils

import android.content.Context
import android.net.ConnectivityManager
import android.util.Base64
import com.music.innertube.models.Thumbnail
import com.music.innertube.models.response.PlayerResponse
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality as InnerTubeXAudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.ExtractedStream
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.PoTokenResult
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.TokenProviderCapabilities
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.generateClientPlaybackNonce
import com.metrolist.innertubex.extraction.strategy.PoTokenProviderKind
import com.metrolist.innertubex.bodyAsTextLimited
import com.metrolist.innertubex.models.YouTubeClient as InnerTubeXYouTubeClient
import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrBootstrap
import com.metrolist.innertubex.sabr.SabrChunk
import com.metrolist.innertubex.sabr.SabrVideoStream
import kotlinx.coroutines.flow.Flow
import com.music.innertube.utils.YouTubeLyricsExtractor
import com.music.innertube.SmartDns
import com.music.innertube.models.IpVersion
import com.music.vivi.constants.AudioQuality
import com.music.vivi.utils.potoken.PoTokenGenerator
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.io.IOException
import okhttp3.Dns
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import io.ktor.http.userAgent
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import timber.log.Timber
import kotlin.time.Clock

/** The sole stream extraction entry point for the Android app using innertubex back-end. */
object InnerTubeXPlayer {
    private const val TAG = "InnerTubeXPlayer"
    private const val STREAM_CLIENT_FAILURE_TTL_MS = 5 * 60 * 1000L
    private const val DEFAULT_STREAM_TTL_SECONDS = 5 * 60
    private const val POTOKEN_WARMUP_VIDEO_ID = "jNQXAC9IVRw"
    private const val MAX_LYRICS_RESPONSE_BYTES = 4 * 1024 * 1024

    @Volatile
    private var cachedIosLyricsVisitorData: String? = null

    private val androidMusicLyricsClient by lazy {
        InnerTubeXYouTubeClient.ANDROID_MUSIC.copy(
            clientVersion = "8.25.52",
            userAgent = "com.google.android.apps.youtube.music/8.25.52 (Linux; U; Android 14) gzip",
            androidSdkVersion = "34",
        )
    }

    private val lyricsJson = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    @Volatile
    private var applicationContext: Context? = null

    @Volatile
    private var currentBundle: ExtractionBundle? = null
    private val bundleMutex = Mutex()
    private val streamClientFailures = java.util.concurrent.ConcurrentHashMap<String, FailedStreamClients>()

    private data class FailedStreamClients(
        val clientNames: Set<String>,
        val failedAtMs: Long,
    )

    @Volatile
    var disabledStreamClients: Set<String> = emptySet()

    @Volatile
    private var lastKnownCookie: String? = null

    @Volatile
    private var isAccountPremiumConfirmed: Boolean? = null

    // Isolated Streaming HttpClient & InnerTube instance
    private val httpClient = HttpClient(OkHttp) {
        engine {
            config {
                dns(object : Dns {
                    override fun lookup(hostname: String): List<InetAddress> {
                        val addresses = Dns.SYSTEM.lookup(hostname)
                        return when (com.music.innertube.YouTube.ipVersion) {
                            IpVersion.IPV4 -> addresses.filterIsInstance<Inet4Address>().ifEmpty { addresses }
                            IpVersion.IPV6 -> addresses.filterIsInstance<Inet6Address>().ifEmpty { addresses }
                            IpVersion.AUTO -> SmartDns.resolveAuto(hostname, addresses)
                        }
                    }
                })
                proxySelector(object : ProxySelector() {
                    override fun select(uri: URI?): List<Proxy> = listOfNotNull(com.music.innertube.YouTube.proxy ?: Proxy.NO_PROXY)
                    override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) { }
                })
                proxyAuthenticator { _, response ->
                    com.music.innertube.YouTube.proxyAuth?.let { auth ->
                        response.request.newBuilder()
                            .header("Proxy-Authorization", auth)
                            .build()
                    } ?: response.request
                }
            }
        }
        expectSuccess = false
        install(ContentNegotiation) {
            json(
                Json {
                    ignoreUnknownKeys = true
                    explicitNulls = false
                    encodeDefaults = true
                }
            )
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 60_000
            connectTimeoutMillis = 30_000
            socketTimeoutMillis = 60_000
        }
    }
    val innerTubeX = InnerTube(httpClient)

    @Synchronized
    fun initialize(context: Context) {
        if (applicationContext == null) applicationContext = context.applicationContext
    }

    private fun syncSessionContext() {
        val youtube = com.music.innertube.YouTube
        innerTubeX.cookie = youtube.cookie
        innerTubeX.visitorData = youtube.visitorData
        innerTubeX.dataSyncId = youtube.dataSyncId
        innerTubeX.useLoginForBrowse = youtube.useLoginForBrowse
        innerTubeX.locale = com.metrolist.innertubex.models.YouTubeLocale(
            gl = youtube.locale.gl,
            hl = youtube.locale.hl,
        )
    }

    suspend fun prewarm() {
        syncSessionContext()
        bundle().extractor.prewarm()
        tokenProvider.prewarm(com.music.innertube.YouTube.cookie)
    }

    suspend fun playerResponseForPlayback(
        videoId: String,
        playlistId: String? = null,
        audioQuality: AudioQuality,
        connectivityManager: ConnectivityManager,
        contentHints: ContentHints = ContentHints(),
        allowBoundedRange: Boolean = true,
    ): Result<PlaybackData> =
        try {
            // 🔥 Inject YouTube auth & network context before extraction
            syncSessionContext()
            val youtube = com.music.innertube.YouTube

            val isHighQualityWanted = audioQuality != AudioQuality.LOW
            val isUserLoggedIn = !youtube.cookie.isNullOrBlank()
            val failedClients = failedStreamClients(videoId)
            val shouldTryPremium = isHighQualityWanted && isUserLoggedIn && "WEB_REMIX" !in failedClients

            var stream: ExtractedStream? = null

            if (shouldTryPremium) {
                val premiumHints =
                    contentHints.copy(
                        isUploaded =
                            contentHints.isUploaded == true ||
                                playlistId == "MLPT" ||
                                playlistId?.contains("MLPT") == true,
                        playbackClientOverrideId = "WEB_REMIX",
                    ).withStreamCapabilities(
                        allowHls = false,
                        allowSabr = false,
                        allowBoundedRange = allowBoundedRange,
                    ).withPremium(true)

                try {
                    val candidate =
                        bundle().extractor.extract(
                            videoId = videoId,
                            hints = premiumHints,
                            excludedClients = failedClients + disabledStreamClients,
                            audioQuality = InnerTubeXAudioQuality.HIGH,
                            clientPlaybackNonce = generateClientPlaybackNonce(),
                        )
                    // Only accept WEB_REMIX if it actually returned a Premium 256+ kbps stream (itag 141 or >= 250kbps)
                    // Free accounts or videos lacking 256k return itag 251/140 on WEB_REMIX, which fail with 403 on Google Video CDN
                    if (candidate != null && (candidate.itag == 141 || (candidate.bitrate ?: 0) >= 250_000)) {
                        stream = candidate
                        Timber.tag(TAG).i("Extracted YouTube Premium 256+ kbps stream for $videoId (client=${candidate.clientName}, itag=${candidate.itag}, bitrate=${candidate.bitrate})")
                    } else {
                        if (candidate != null) {
                            Timber.tag(TAG).d("WEB_REMIX returned non-premium stream (itag=${candidate.itag}, bitrate=${candidate.bitrate}); falling back to standard extraction")
                        }
                        markStreamClientFailed(videoId, "WEB_REMIX")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).w(e, "WEB_REMIX extraction failed for $videoId; falling back to standard extraction")
                    markStreamClientFailed(videoId, "WEB_REMIX")
                }
            }

            if (stream == null) {
                val standardHints =
                    contentHints.copy(
                        isUploaded =
                            contentHints.isUploaded == true ||
                                playlistId == "MLPT" ||
                                playlistId?.contains("MLPT") == true,
                    ).withStreamCapabilities(
                        allowHls = false,
                        allowSabr = false,
                        allowBoundedRange = allowBoundedRange,
                    )
                val standardExcludedClients = failedStreamClients(videoId) + disabledStreamClients + "WEB_REMIX"
                stream =
                    requireNotNull(
                        bundle().extractor.extract(
                            videoId = videoId,
                            hints = standardHints,
                            excludedClients = standardExcludedClients,
                            audioQuality = audioQuality.toInnerTubeX(connectivityManager),
                            clientPlaybackNonce = generateClientPlaybackNonce(),
                        ),
                    ) { "InnerTubeX returned no playable stream" }
            }

            check(stream.sabrBootstrap == null) { "SABR is not supported by this playback engine" }
            Result.success(stream.toPlaybackData())
        } catch (error: CancellationException) {
            throw error
        } catch (error: StreamResolveException) {
            val cause = error.cause
            Result.failure(
                if (error.reason == StreamResolveException.Reason.NETWORK && cause != null) {
                    cause
                } else {
                    error
                },
            )
        } catch (error: Exception) {
            Result.failure(error)
        }

    data class VideoPlaybackData(
        val videoUrl: String,
        val headers: Map<String, String>,
        val videoWidth: Int?,
        val videoHeight: Int?,
        val videoMimeType: String,
        val videoBitrate: Int,
        val availableVideoHeights: List<Int>,
        val expiresInSeconds: Int,
        val clientName: String,
        val requireBoundedRange: Boolean,
        val useRangeChunks: Boolean,
        val rangeChunkSizeBytes: Long,
        val contentLengthBytes: Long?,
        val isHls: Boolean,
        val sabrVideoBootstrap: SabrBootstrap? = null,
    )

    suspend fun extractVideoStream(
        videoId: String,
        maxVideoHeight: Int? = 1080,
    ): Result<VideoPlaybackData> =
        try {
            syncSessionContext()
            if (innerTubeX.visitorData.isNullOrBlank()) {
                runNonCancellation {
                    com.music.innertube.YouTube.refreshVisitorData().getOrNull()?.also { freshVisitor ->
                        innerTubeX.visitorData = freshVisitor
                    }
                }
            }
            val hints = ContentHints(
                wantVideo = true,
                maxVideoHeight = maxVideoHeight,
            ).withStreamCapabilities(
                allowHls = true,
                allowSabr = true,
                allowBoundedRange = true,
            )
            val stream = requireNotNull(
                bundle().extractor.extract(
                    videoId = videoId,
                    hints = hints,
                    excludedClients = failedStreamClients(videoId) + disabledStreamClients,
                    audioQuality = InnerTubeXAudioQuality.AUTO,
                    clientPlaybackNonce = generateClientPlaybackNonce(),
                )
            ) { "InnerTubeX returned no playable stream for video=$videoId" }

            val sabrBootstrap = stream.sabrVideoBootstrap
            val resolvedVideoUrl = stream.videoUrl?.takeIf { it.isNotBlank() }
                ?: sabrBootstrap?.let { bootstrap ->
                    "sabr-video://$videoId?itag=${bootstrap.selectedVideoFormat?.itag ?: stream.videoItag ?: 0}"
                }
                ?: throw IllegalStateException("InnerTubeX did not return a video stream for $videoId (client=${stream.clientName})")
            val rawMime = stream.videoMimeType
                ?: sabrBootstrap?.selectedVideoMimeType?.substringBefore(';')?.trim()
                ?: stream.mimeType
                ?: "video/mp4"
            val fullMime = stream.videoCodecs?.takeIf { it.isNotBlank() }?.let { codecs ->
                if (rawMime.contains("codecs=", ignoreCase = true)) rawMime else "$rawMime; codecs=\"$codecs\""
            } ?: sabrBootstrap?.selectedVideoMimeType ?: rawMime
            val isHls = sabrBootstrap == null && (
                rawMime.contains("mpegurl", ignoreCase = true) ||
                    resolvedVideoUrl.contains("/hls_playlist/", ignoreCase = true) ||
                    resolvedVideoUrl.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
                )
            val expiresSec = stream.expiresAt
                ?.let { ((it.toEpochMilliseconds() - Clock.System.now().toEpochMilliseconds()) / 1000L).toInt() }
                ?.coerceAtLeast(120)
                ?: DEFAULT_STREAM_TTL_SECONDS

            Result.success(
                VideoPlaybackData(
                    videoUrl = resolvedVideoUrl,
                    headers = stream.headers,
                    videoWidth = stream.videoWidth ?: sabrBootstrap?.selectedVideoWidth,
                    videoHeight = stream.videoHeight ?: sabrBootstrap?.selectedVideoHeight,
                    videoMimeType = fullMime,
                    videoBitrate = stream.videoBitrate ?: sabrBootstrap?.selectedVideoBitrate ?: 0,
                    availableVideoHeights = stream.availableVideoHeights,
                    expiresInSeconds = expiresSec,
                    clientName = stream.clientName,
                    requireBoundedRange = stream.requireBoundedRange,
                    useRangeChunks = stream.useRangeChunks,
                    rangeChunkSizeBytes = stream.rangeChunkSizeBytes,
                    contentLengthBytes = stream.videoContentLengthBytes ?: sabrBootstrap?.selectedVideoContentLengthBytes,
                    isHls = isHls,
                    sabrVideoBootstrap = sabrBootstrap,
                )
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: StreamResolveException) {
            val cause = error.cause
            Result.failure(
                if (error.reason == StreamResolveException.Reason.NETWORK && cause != null) {
                    cause
                } else {
                    error
                },
            )
        } catch (error: Exception) {
            Result.failure(error)
        }

    /**
     * Opens a live SABR video segment stream backed by [httpClient] and synchronized to [playbackPositionMs].
     */
    @OptIn(ExperimentalSabrApi::class)
    fun openSabrVideoChunks(
        bootstrap: SabrBootstrap,
        initialPlayerTimeMs: Long = 0L,
        playbackPositionMs: (() -> Long)? = null,
    ): Flow<SabrChunk> =
        SabrVideoStream(
            httpClient = httpClient,
            bootstrap = bootstrap,
            playbackPositionMs = playbackPositionMs,
            initialPlayerTimeMs = initialPlayerTimeMs,
            logger = logger,
            tokenSupplier = {
                val visitorData = innerTubeX.visitorData ?: com.music.innertube.YouTube.visitorData.orEmpty()
                if (visitorData.isBlank()) {
                    null
                } else {
                    tokenProvider.getPoToken(bootstrap.videoId, visitorData, com.music.innertube.YouTube.cookie)
                        ?.streamingDataToken
                        ?.let { rawToken ->
                            runCatching {
                                Base64.decode(rawToken, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                            }.getOrNull()
                        }
                }
            },
        ).chunks()

    /**
     * Fetches synced LRC (or plain fallback) lyrics from YouTube Music via `innertubex`.
     * Uses an isolated visitor-free session whenever web session state hides `IOS_MUSIC` timed lines.
     */
    suspend fun getYouTubeMusicLyrics(videoId: String): Result<String> =
        try {
            syncSessionContext()
            val resolved = fetchYouTubeMusicLyricsForId(videoId)
                ?: applicationContext
                    ?.let { AudioVideoMatchCache.getCounterpart(it, videoId, MediaFormatMode.SONG)?.id }
                    ?.takeIf { it.isNotBlank() && it != videoId }
                    ?.let { fetchYouTubeMusicLyricsForId(it) }
            if (!resolved.isNullOrBlank()) {
                Result.success(resolved)
            } else {
                Result.failure(IllegalStateException("Lyrics unavailable"))
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }

    private suspend inline fun <T> runNonCancellation(block: () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    private suspend fun postIosMusicLyrics(
        endpoint: String,
        visitorData: String?,
        videoId: String? = null,
        browseId: String? = null,
        fields: String? = null,
    ): JsonObject {
        val client = InnerTubeXYouTubeClient.IOS_MUSIC
        val contextObj = lyricsJson.encodeToJsonElement(
            client.toContext(innerTubeX.locale, visitorData, null),
        )
        val body = buildJsonObject {
            put("context", contextObj)
            videoId?.let { put("videoId", it) }
            browseId?.let { put("browseId", it) }
        }
        val response = httpClient.post("https://music.youtube.com/youtubei/v1/$endpoint") {
            parameter("prettyPrint", false)
            fields?.let { parameter("fields", it) }
            header("X-YouTube-Client-Name", client.clientId)
            header("X-YouTube-Client-Version", client.clientVersion)
            visitorData?.takeIf(String::isNotBlank)?.let { header("X-Goog-Visitor-Id", it) }
            userAgent(client.userAgent)
            setBody(TextContent(body.toString(), ContentType.Application.Json))
        }
        if (response.status.value !in 200..299) {
            throw IllegalStateException("YouTube Music $endpoint failed with HTTP ${response.status.value}")
        }
        return lyricsJson.parseToJsonElement(response.bodyAsTextLimited(MAX_LYRICS_RESPONSE_BYTES)).jsonObject
    }

    private fun extractSyncedLrc(json: JsonObject?): String? {
        if (json == null) return null
        val timed = YouTubeLyricsExtractor.extractTimedLyrics(json)
        if (timed.none { it.startMs > 0L || it.endMs > 0L }) return null
        return YouTubeLyricsExtractor.formatTimedLyricsAsLrc(timed)?.takeIf { it.isNotBlank() }
    }

    private fun extractPlainLyricsText(json: JsonObject?): String? {
        if (json == null) return null
        YouTubeLyricsExtractor.extractLyricsText(json)?.takeIf { it.isNotBlank() }?.let { return it }
        return YouTubeLyricsExtractor.extractTimedLyrics(json)
            .mapNotNull { it.text.trim().takeIf(String::isNotEmpty) }
            .takeIf { it.isNotEmpty() }
            ?.joinToString("\n")
    }

    private suspend fun fetchYouTubeMusicLyricsForId(targetVideoId: String): String? {
        val nextJson = runNonCancellation {
            postIosMusicLyrics(
                endpoint = "next",
                visitorData = null,
                videoId = targetVideoId,
                fields = "responseContext.visitorData,contents.singleColumnMusicWatchNextResultsRenderer",
            )
        } ?: runNonCancellation {
            val raw = innerTubeX.next(
                client = InnerTubeXYouTubeClient.WEB_REMIX,
                videoId = targetVideoId,
            ).bodyAsTextLimited(MAX_LYRICS_RESPONSE_BYTES)
            lyricsJson.parseToJsonElement(raw).jsonObject
        } ?: return null

        val browseId = YouTubeLyricsExtractor.extractLyricsBrowseEndpoint(nextJson)
            ?.browseId
            ?.takeIf { it.isNotBlank() }
            ?: return null
        val freshIosVisitorData = nextJson["responseContext"]
            ?.jsonObject
            ?.get("visitorData")
            ?.jsonPrimitive
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }

        val androidJson = if (!innerTubeX.cookie.isNullOrBlank()) {
            runNonCancellation {
                val raw = innerTubeX.browse(
                    client = androidMusicLyricsClient,
                    browseId = browseId,
                    setLogin = true,
                ).bodyAsTextLimited(MAX_LYRICS_RESPONSE_BYTES)
                lyricsJson.parseToJsonElement(raw).jsonObject
            }
        } else {
            null
        }
        extractSyncedLrc(androidJson)?.let { return it }

        val initialIosVisitorData = cachedIosLyricsVisitorData ?: freshIosVisitorData
        var iosBrowseJson = runNonCancellation {
            postIosMusicLyrics(
                endpoint = "browse",
                visitorData = initialIosVisitorData,
                browseId = browseId,
            )
        }
        extractSyncedLrc(iosBrowseJson)?.let { lrc ->
            if (!initialIosVisitorData.isNullOrBlank()) {
                cachedIosLyricsVisitorData = initialIosVisitorData
            }
            return lrc
        }

        if (cachedIosLyricsVisitorData != null && freshIosVisitorData != null && freshIosVisitorData != cachedIosLyricsVisitorData) {
            cachedIosLyricsVisitorData = null
            iosBrowseJson = runNonCancellation {
                postIosMusicLyrics(
                    endpoint = "browse",
                    visitorData = freshIosVisitorData,
                    browseId = browseId,
                )
            }
            extractSyncedLrc(iosBrowseJson)?.let { lrc ->
                cachedIosLyricsVisitorData = freshIosVisitorData
                return lrc
            }
        }

        extractPlainLyricsText(iosBrowseJson)?.let { return it }
        extractPlainLyricsText(androidJson)?.let { return it }

        val webJson = runNonCancellation {
            val raw = innerTubeX.browse(
                client = InnerTubeXYouTubeClient.WEB_REMIX,
                browseId = browseId,
            ).bodyAsTextLimited(MAX_LYRICS_RESPONSE_BYTES)
            lyricsJson.parseToJsonElement(raw).jsonObject
        }
        return extractPlainLyricsText(webJson)
    }

    fun markStreamClientFailed(
        videoId: String,
        clientName: String,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        streamClientFailures.compute(videoId) { _, failures ->
            FailedStreamClients(failures?.clientNames.orEmpty() + clientName, nowMs)
        }
    }

    fun clearStreamClientFailures() {
        streamClientFailures.clear()
    }

    suspend fun refreshAfterStreamRejection(): Boolean = bundle().cipherService.refreshAfterStreamRejection()

    fun failedStreamClients(
        videoId: String,
        nowMs: Long = System.currentTimeMillis(),
    ): Set<String> {
        val failures = streamClientFailures[videoId] ?: return emptySet()
        if ((nowMs - failures.failedAtMs) !in 0 until STREAM_CLIENT_FAILURE_TTL_MS) {
            streamClientFailures.remove(videoId, failures)
            return emptySet()
        }
        return failures.clientNames
    }

    private suspend fun bundle(): ExtractionBundle {
        val currentGeneration = 0L // Hardcode logic generation since we don't hot-reload proxies in this hybrid mode
        currentBundle?.let { return it }
        return bundleMutex.withLock {
            currentBundle?.let { return@withLock it }
            try {
                currentBundle?.cipherService?.dispose()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                logger.log(
                    com.metrolist.innertubex.InnerTubeLogEvent(
                        level = InnerTubeLogLevel.WARN,
                        tag = TAG,
                        message = "old cipher disposal failed",
                        details = mapOf("exceptionType" to (error::class.simpleName ?: "unknown")),
                    ),
                )
            }

            val remoteStore = RemotePlayerConfigStore(httpClient, configRepository, logger)
            val cipherService = YouTubeCipherService(httpClient, remoteStore, logger)
            val extractor =
                InnerTubeExtractor(
                    configParser =
                        YtConfigParserImpl(
                            httpClient,
                            innerTubeX,
                            remoteStore,
                            logger,
                        ),
                    cipherService = cipherService,
                    innerTube = innerTubeX,
                    tokenProvider = tokenProvider,
                    logger = logger,
                )
            ExtractionBundle(currentGeneration, cipherService, extractor).also { currentBundle = it }
        }
    }

    private val configRepository: PlayerConfigRepository by lazy {
        AndroidPlayerConfigRepository(requireNotNull(applicationContext) { "InnerTubeXPlayer is not initialized" })
    }

    private val poTokenGenerator: PoTokenGenerator by lazy {
        PoTokenGenerator(requireNotNull(applicationContext) { "InnerTubeXPlayer is not initialized" })
    }

    private val tokenProvider =
        object : TokenProvider {
            override val capabilities =
                TokenProviderCapabilities(
                    providers = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                    usesWebView = true,
                )

            override fun peekCachedPoToken(
                videoId: String,
                visitorData: String,
                cookie: String?,
            ): PoTokenResult? {
                val effectiveVisitorData = visitorData.ifBlank {
                    innerTubeX.visitorData ?: com.music.innertube.YouTube.visitorData.orEmpty()
                }
                if (effectiveVisitorData.isBlank()) return null
                return poTokenGenerator.peekCachedWebClientPoToken(videoId, effectiveVisitorData)?.let { token ->
                    PoTokenResult(
                        playerRequestToken = token.playerRequestPoToken,
                        streamingDataToken = token.streamingDataPoToken,
                        visitorData = effectiveVisitorData,
                    )
                }
            }

            override suspend fun getPoToken(
                videoId: String,
                visitorData: String,
                cookie: String?,
            ): PoTokenResult? {
                val effectiveVisitorData = visitorData.ifBlank {
                    innerTubeX.visitorData ?: com.music.innertube.YouTube.visitorData.orEmpty()
                }
                return poTokenGenerator.getWebClientPoToken(videoId, effectiveVisitorData)?.let { token ->
                    PoTokenResult(
                        playerRequestToken = token.playerRequestPoToken,
                        streamingDataToken = token.streamingDataPoToken,
                        visitorData = effectiveVisitorData,
                    )
                }
            }

            override suspend fun prewarm(cookie: String?) {
                val visitorData = innerTubeX.visitorData ?: com.music.innertube.YouTube.visitorData
                if (!visitorData.isNullOrBlank()) {
                    poTokenGenerator.getWebClientPoToken(POTOKEN_WARMUP_VIDEO_ID, visitorData)
                }
            }

            override suspend fun close() {
                poTokenGenerator.close()
            }
        }

    private val logger =
        InnerTubeLogger { event ->
            val details = event.details.entries.joinToString(prefix = " [", postfix = "]") { "${it.key}=${it.value}" }
            val message = event.message + details.takeUnless { event.details.isEmpty() }.orEmpty()
            when (event.level) {
                InnerTubeLogLevel.DEBUG -> Timber.tag(event.tag).d(message)
                InnerTubeLogLevel.INFO -> Timber.tag(event.tag).i(message)
                InnerTubeLogLevel.WARN -> Timber.tag(event.tag).w(message)
                InnerTubeLogLevel.ERROR -> Timber.tag(event.tag).e(message)
            }
        }

    class PlaybackData(
        val audioConfig: PlayerResponse.PlayerConfig.AudioConfig?,
        val videoDetails: PlayerResponse.VideoDetails?,
        val playbackTracking: PlayerResponse.PlaybackTracking?,
        val format: PlayerResponse.StreamingData.Format,
        val streamUrl: String,
        val streamExpiresInSeconds: Int,
        val streamClient: String,
        val streamHeaders: Map<String, String>,
        val requireBoundedRange: Boolean,
        val rangeChunkSizeBytes: Long,
        val useRangeChunks: Boolean,
        val isSaavnStream: Boolean = false,
        val clientPlaybackNonce: String? = null,
    )

    private data class ExtractionBundle(
        val transportGeneration: Long,
        val cipherService: YouTubeCipherService,
        val extractor: InnerTubeExtractor,
    )

    private class AndroidPlayerConfigRepository(context: Context) : PlayerConfigRepository {
        override val enabled: Boolean = false
        override val sourceUrl: String = ""
        override val defaultSourceUrl: String = ""
        override var cachedJson: String = ""
        override var cachedAtMs: Long = 0L
        override var cachedSourceUrl: String = ""
        override var cachedEtag: String = ""
    }

    private fun AudioQuality.toInnerTubeX(connectivityManager: ConnectivityManager): InnerTubeXAudioQuality =
        when (this) {
            AudioQuality.HIGH -> InnerTubeXAudioQuality.HIGH
            AudioQuality.LOW -> InnerTubeXAudioQuality.LOW
            AudioQuality.AUTO -> InnerTubeXAudioQuality.AUTO
        }


    private fun ExtractedStream.toPlaybackData(): PlaybackData {
        val metadata = mediaMetadata
        val tracking = playbackTracking
        val fullMimeType =
            if (codecs.isNullOrBlank()) {
                mimeType.orEmpty()
            } else {
                "${mimeType.orEmpty()}; codecs=\"$codecs\""
            }
        return PlaybackData(
            audioConfig =
                if (loudnessDb != null || perceptualLoudnessDb != null) {
                    PlayerResponse.PlayerConfig.AudioConfig(loudnessDb, perceptualLoudnessDb)
                } else {
                    null
                },
            videoDetails =
                metadata?.let {
                    PlayerResponse.VideoDetails(
                        videoId = videoId,
                        title = it.title,
                        author = it.author,
                        channelId = it.channelId.orEmpty(),
                        lengthSeconds = it.durationSeconds?.toString().orEmpty(),
                        musicVideoType = it.musicVideoType,
                        viewCount = it.viewCount,
                        thumbnail = com.music.innertube.models.Thumbnails(
                            it.thumbnails.map { thumbnail ->
                                Thumbnail(thumbnail.url, thumbnail.width, thumbnail.height)
                            },
                        )
                    )
                },
            playbackTracking =
                tracking?.let {
                    PlayerResponse.PlaybackTracking(
                        videostatsPlaybackUrl =
                            it.playbackUrl?.let(PlayerResponse.PlaybackTracking::VideostatsPlaybackUrl),
                        videostatsWatchtimeUrl =
                            it.watchtimeUrl?.let(PlayerResponse.PlaybackTracking::VideostatsWatchtimeUrl),
                        atrUrl = null,
                        videostatsScheduledFlushWalltimeSeconds = it.scheduledFlushWalltimeSeconds,
                        videostatsDefaultFlushIntervalSeconds = it.defaultFlushIntervalSeconds,
                    )
                },
            clientPlaybackNonce = tracking?.clientPlaybackNonce,
            format =
                PlayerResponse.StreamingData.Format(
                    itag = itag,
                    url = audioUrl,
                    mimeType = fullMimeType,
                    bitrate = bitrate ?: 0,
                    width = null,
                    height = null,
                    contentLength = contentLengthBytes,
                    quality = "",
                    fps = null,
                    qualityLabel = null,
                    averageBitrate = bitrate,
                    audioQuality = null,
                    approxDurationMs = metadata?.durationSeconds?.times(1000)?.toString(),
                    audioSampleRate = sampleRate,
                    audioChannels = null,
                    loudnessDb = loudnessDb,
                    lastModified = null,
                    signatureCipher = null,
                    cipher = null,
                    audioTrack = null,
                ),
            streamUrl = audioUrl,
            streamExpiresInSeconds =
                expiresAt
                    ?.let { ((it.toEpochMilliseconds() - Clock.System.now().toEpochMilliseconds()) / 1000L).toInt() }
                    ?.coerceAtLeast(1)
                    ?: DEFAULT_STREAM_TTL_SECONDS,
            streamClient = clientName,
            streamHeaders = headers,
            requireBoundedRange = this.requireBoundedRange,
            rangeChunkSizeBytes = this.rangeChunkSizeBytes,
            useRangeChunks = this.useRangeChunks,
        )
    }
}
