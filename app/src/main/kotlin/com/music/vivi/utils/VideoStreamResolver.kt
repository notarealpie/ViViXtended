/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.metrolist.innertubex.sabr.SabrBootstrap
import com.music.innertube.NewPipeExtractor
import com.music.innertube.YouTube
import com.music.innertube.models.IpVersion
import com.music.innertube.models.YouTubeClient
import com.music.innertube.models.response.PlayerResponse
import com.music.vivi.constants.VideoQuality
import com.music.vivi.utils.cipher.CipherDeobfuscator
import com.music.vivi.utils.sabr.EjsNTransformSolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class ResolvedVideoStream(
    val quality: VideoQuality,
    val height: Int,
    val width: Int?,
    val fps: Int?,
    val mimeType: String,
    val url: String,
    val headers: Map<String, String>,
    val isProgressive: Boolean,
    val bitrate: Int,
    val requireBoundedRange: Boolean = false,
    val useRangeChunks: Boolean = false,
    val rangeChunkSizeBytes: Long = 512L * 1024L,
    val contentLengthBytes: Long? = null,
    val isHls: Boolean = false,
    val sabrBootstrap: SabrBootstrap? = null,
) {
    val isSabr: Boolean
        get() = sabrBootstrap != null

    val shortLabel: String
        get() = "${height}p"

    val badgeText: String?
        get() = when {
            height >= 2160 -> "4K"
            height >= 1440 -> "2K"
            height >= 720 -> "HD"
            else -> null
        }

    val isHighFrameRate: Boolean
        get() = (fps ?: 0) >= 48
}

data class ResolvedVideoStreamSet(
    val videoId: String,
    val streams: List<ResolvedVideoStream>,
    val fetchedAtMs: Long,
    val expiresInSeconds: Int,
    val clientName: String = "",
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        val safeTtlMs = (expiresInSeconds.coerceAtLeast(120) - 60L) * 1000L
        return (nowMs - fetchedAtMs) >= safeTtlMs
    }
}

/**
 * Resolves playable direct and HLS YouTube video streams (144p..2160p) primarily
 * via [InnerTubeXPlayer] (`innertubex`) with bounded-range client metadata, falling
 * back cleanly to tokenized InnerTube [YouTube.player] and [NewPipeExtractor].
 */
object VideoStreamResolver {
    private const val TAG = "VideoStreamResolver"
    private const val DEFAULT_EXPIRES_SECONDS = 1800
    private const val DEFAULT_RANGE_CHUNK_BYTES = 512L * 1024L

    private val BOUNDED_RANGE_CLIENTS = setOf("ANDROID_VR", "IOS", "TVHTML5_SIMPLY")
    private val CHUNKED_RANGE_CLIENTS = setOf("ANDROID_VR", "TVHTML5_SIMPLY")

    private val VIDEO_CLIENTS: List<YouTubeClient> = listOf(
        // Skip ANDROID_VR_* here: YouTube returns 403 on subsequent range chunks after initial metadata.
        YouTubeClient.IOS,
        YouTubeClient.TVHTML5,
        YouTubeClient.TVHTML5_SIMPLY_EMBEDDED_PLAYER,
        YouTubeClient.WEB_REMIX,
        YouTubeClient.MOBILE,
    )

    internal val sharedHttpClient: OkHttpClient = OkHttpClient.Builder()
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                val addresses = Dns.SYSTEM.lookup(hostname)
                return when (YouTube.ipVersion) {
                    IpVersion.IPV4 -> addresses.filterIsInstance<Inet4Address>().ifEmpty { addresses }
                    IpVersion.IPV6 -> addresses.filterIsInstance<Inet6Address>().ifEmpty { addresses }
                    IpVersion.AUTO -> addresses
                }
            }
        })
        .proxySelector(object : ProxySelector() {
            override fun select(uri: URI?): List<Proxy> = listOf(YouTube.proxy ?: Proxy.NO_PROXY)
            override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {}
        })
        .proxyAuthenticator { _, response ->
            YouTube.proxyAuth?.let { auth ->
                response.request.newBuilder().header("Proxy-Authorization", auth).build()
            } ?: response.request
        }
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val streamCache = ConcurrentHashMap<String, ResolvedVideoStreamSet>()

    suspend fun resolveStreams(
        videoId: String,
        preferredMaxHeight: Int? = 1080,
        forceRefresh: Boolean = false,
    ): Result<ResolvedVideoStreamSet> = withContext(Dispatchers.IO) {
        val existingValid = if (!forceRefresh) {
            streamCache[videoId]?.takeUnless { it.isExpired() }
        } else {
            null
        }

        if (existingValid != null && hasPlayableStreamForTarget(existingValid, preferredMaxHeight)) {
            return@withContext Result.success(existingValid)
        }

        val preservedStreams = existingValid?.streams?.filter { it.url.isNotBlank() }.orEmpty()
        var lastError: Throwable? = null

        val innerTubeXAttempt = extractViaInnerTubeX(videoId, preferredMaxHeight)
        innerTubeXAttempt.getOrNull()?.let { streamSet ->
            val merged = mergeStreamSets(streamSet, preservedStreams)
            streamCache[videoId] = merged
            Timber.tag(TAG).d(
                "Resolved ${merged.streams.count { it.url.isNotBlank() }} playable/${merged.streams.size} listed video streams for $videoId via InnerTubeX"
            )
            return@withContext Result.success(merged)
        }
        lastError = innerTubeXAttempt.exceptionOrNull()

        val fallbackSet = extractViaDirectClients(videoId)
            ?: extractViaNewPipe(videoId)

        if (fallbackSet != null) {
            val merged = mergeStreamSets(fallbackSet, preservedStreams)
            streamCache[videoId] = merged
            return@withContext Result.success(merged)
        }

        Result.failure(lastError ?: IllegalStateException("No playable video streams available for $videoId"))
    }

    private fun hasPlayableStreamForTarget(
        streamSet: ResolvedVideoStreamSet,
        preferredMaxHeight: Int?,
    ): Boolean {
        val playable = streamSet.streams.filter { it.url.isNotBlank() }
        if (playable.isEmpty()) return false
        if (preferredMaxHeight == null) return true
        val targetQuality = VideoQuality.fromHeight(preferredMaxHeight)
        if (playable.any { it.quality == targetQuality }) return true
        // If only a single height was requested earlier and target height isn't listed as lazy placeholder, accept closest.
        return streamSet.streams.none { it.quality == targetQuality }
    }

    private fun mergeStreamSets(
        primary: ResolvedVideoStreamSet,
        preservedPlayable: List<ResolvedVideoStream>,
    ): ResolvedVideoStreamSet {
        if (preservedPlayable.isEmpty()) return primary
        val merged = deduplicateByQuality(primary.streams + preservedPlayable)
        return primary.copy(streams = merged)
    }

    private suspend fun extractViaInnerTubeX(
        videoId: String,
        preferredMaxHeight: Int?,
    ): Result<ResolvedVideoStreamSet> = runCatching {
        val data = InnerTubeXPlayer.extractVideoStream(
            videoId = videoId,
            maxVideoHeight = preferredMaxHeight ?: 1080,
        ).getOrThrow()

        val resolvedStreams = when {
            data.isHls -> parseHlsPlaylistStreams(data)
            data.sabrVideoBootstrap != null -> sabrStreamsFromBootstrap(videoId, data)
            else -> {
                val resolvedHeight = data.videoHeight ?: preferredMaxHeight ?: 720
                val activeStream = ResolvedVideoStream(
                    quality = VideoQuality.fromHeight(resolvedHeight),
                    height = resolvedHeight,
                    width = data.videoWidth,
                    fps = null,
                    mimeType = data.videoMimeType,
                    url = data.videoUrl,
                    headers = data.headers,
                    isProgressive = false,
                    bitrate = data.videoBitrate,
                    requireBoundedRange = data.requireBoundedRange,
                    useRangeChunks = data.useRangeChunks,
                    rangeChunkSizeBytes = data.rangeChunkSizeBytes.takeIf { it > 0L } ?: DEFAULT_RANGE_CHUNK_BYTES,
                    contentLengthBytes = data.contentLengthBytes,
                    isHls = false,
                )
                val advertisedPlaceholders = data.availableVideoHeights
                    .filter { it > 0 && VideoQuality.fromHeight(it) != activeStream.quality }
                    .map { h ->
                        ResolvedVideoStream(
                            quality = VideoQuality.fromHeight(h),
                            height = h,
                            width = null,
                            fps = null,
                            mimeType = data.videoMimeType,
                            url = "",
                            headers = data.headers,
                            isProgressive = false,
                            bitrate = 0,
                        )
                    }
                listOf(activeStream) + advertisedPlaceholders
            }
        }

        val deduplicated = deduplicateByQuality(resolvedStreams)
        check(deduplicated.any { it.url.isNotBlank() }) {
            "InnerTubeX extracted no usable video stream for $videoId"
        }

        ResolvedVideoStreamSet(
            videoId = videoId,
            streams = deduplicated,
            fetchedAtMs = System.currentTimeMillis(),
            expiresInSeconds = data.expiresInSeconds,
            clientName = data.clientName,
        )
    }

    internal fun sabrStreamsFromBootstrap(
        videoId: String,
        data: InnerTubeXPlayer.VideoPlaybackData,
    ): List<ResolvedVideoStream> {
        val bootstrap = data.sabrVideoBootstrap ?: return emptyList()
        val selectedHeight = data.videoHeight ?: bootstrap.selectedVideoHeight ?: 720
        val selectedStream = bootstrap.selectedVideoFormat?.let { format ->
            ResolvedVideoStream(
                quality = VideoQuality.fromHeight(selectedHeight),
                height = selectedHeight,
                width = data.videoWidth ?: bootstrap.selectedVideoWidth,
                fps = null,
                mimeType = data.videoMimeType,
                url = "sabr-video://$videoId?itag=${format.itag}&h=$selectedHeight",
                headers = emptyMap(),
                isProgressive = false,
                bitrate = data.videoBitrate,
                contentLengthBytes = data.contentLengthBytes ?: bootstrap.selectedVideoContentLengthBytes,
                isHls = false,
                sabrBootstrap = bootstrap,
            )
        }
        val variantStreams = bootstrap.videoVariants.map { variant ->
            val variantBootstrap = bootstrap.withVideoVariant(variant)
            ResolvedVideoStream(
                quality = VideoQuality.fromHeight(variant.height),
                height = variant.height,
                width = variant.width,
                fps = null,
                mimeType = variant.mimeType,
                url = "sabr-video://$videoId?itag=${variant.format.itag}&h=${variant.height}",
                headers = emptyMap(),
                isProgressive = false,
                bitrate = variant.bitrate,
                contentLengthBytes = variant.contentLengthBytes,
                isHls = false,
                sabrBootstrap = variantBootstrap,
            )
        }
        return variantStreams + listOfNotNull(selectedStream)
    }

    private fun parseHlsPlaylistStreams(data: InnerTubeXPlayer.VideoPlaybackData): List<ResolvedVideoStream> {
        val variants = runCatching {
            val reqBuilder = Request.Builder().url(data.videoUrl)
            data.headers.forEach { (k, v) -> reqBuilder.header(k, v) }
            sharedHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val body = resp.body.string()
                parseHlsMasterPlaylist(
                    masterUrl = data.videoUrl,
                    manifest = body,
                    headers = data.headers,
                )
            }
        }.getOrNull().orEmpty()

        if (variants.isNotEmpty()) return variants

        val fallbackHeight = data.videoHeight ?: 720
        return listOf(
            ResolvedVideoStream(
                quality = VideoQuality.fromHeight(fallbackHeight),
                height = fallbackHeight,
                width = data.videoWidth,
                fps = null,
                mimeType = "application/x-mpegURL",
                url = data.videoUrl,
                headers = data.headers,
                isProgressive = false,
                bitrate = data.videoBitrate,
                requireBoundedRange = false,
                useRangeChunks = false,
                rangeChunkSizeBytes = 0L,
                isHls = true,
            )
        )
    }

    internal fun parseHlsMasterPlaylist(
        masterUrl: String,
        manifest: String,
        headers: Map<String, String>,
    ): List<ResolvedVideoStream> {
        val baseUri = runCatching { URI(masterUrl) }.getOrNull()
        val resRegex = Regex("""RESOLUTION=(\d+)x(\d+)""")
        val bwRegex = Regex("""BANDWIDTH=(\d+)""")
        val fpsRegex = Regex("""FRAME-RATE=([\d.]+)""")
        val codecsRegex = Regex("""CODECS="([^"]+)"""")

        val lines = manifest.lines()
        val streams = mutableListOf<ResolvedVideoStream>()
        var pendingInf: String? = null

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXT-X-STREAM-INF:")) {
                pendingInf = line
                continue
            }
            if (line.startsWith("#")) continue

            val inf = pendingInf
            pendingInf = null
            if (inf == null) continue

            val resMatch = resRegex.find(inf) ?: continue
            val width = resMatch.groupValues[1].toIntOrNull()
            val height = resMatch.groupValues[2].toIntOrNull() ?: continue
            val bitrate = bwRegex.find(inf)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val fps = fpsRegex.find(inf)?.groupValues?.get(1)?.toDoubleOrNull()?.toInt()
            val codecs = codecsRegex.find(inf)?.groupValues?.get(1)
            val resolvedUrl = if (line.startsWith("http://") || line.startsWith("https://")) {
                line
            } else {
                baseUri?.resolve(line)?.toString() ?: line
            }
            streams += ResolvedVideoStream(
                quality = VideoQuality.fromHeight(height),
                height = height,
                width = width,
                fps = fps,
                mimeType = codecs?.let { "video/mp4; codecs=\"$it\"" } ?: "application/x-mpegURL",
                url = resolvedUrl,
                headers = headers,
                isProgressive = false,
                bitrate = bitrate,
                requireBoundedRange = false,
                useRangeChunks = false,
                rangeChunkSizeBytes = 0L,
                isHls = true,
            )
        }
        return streams
    }

    private suspend fun extractViaDirectClients(videoId: String): ResolvedVideoStreamSet? {
        var bestFallbackSet: ResolvedVideoStreamSet? = null
        var cachedSts: Int? = null
        var stsResolved = false

        for (client in VIDEO_CLIENTS) {
            try {
                if (client.useSignatureTimestamp && !stsResolved) {
                    cachedSts = runCatching { CipherDeobfuscator.signatureTimestamp() }.getOrNull()
                        ?: NewPipeExtractor.getSignatureTimestamp(videoId).getOrNull()
                    stsResolved = true
                }
                val response = YouTube.player(
                    videoId = videoId,
                    client = client,
                    signatureTimestamp = if (client.useSignatureTimestamp) cachedSts else null,
                ).getOrNull() ?: continue
                val streamingData = response.streamingData ?: continue
                val headers = buildHeadersForClient(client)
                val bounded = client.clientName in BOUNDED_RANGE_CLIENTS
                val chunked = client.clientName in CHUNKED_RANGE_CLIENTS

                val candidates = mutableListOf<ResolvedVideoStream>()

                for (format in streamingData.adaptiveFormats.orEmpty()) {
                    if (!isPlayableVideoFormat(format)) continue
                    val resolvedUrl = resolveFormatUrl(format, videoId) ?: continue
                    val height = format.height ?: parseHeightFromLabel(format.qualityLabel) ?: continue
                    candidates += ResolvedVideoStream(
                        quality = VideoQuality.fromHeight(height),
                        height = height,
                        width = format.width,
                        fps = format.fps,
                        mimeType = format.mimeType,
                        url = resolvedUrl,
                        headers = headers,
                        isProgressive = false,
                        bitrate = format.bitrate,
                        requireBoundedRange = bounded,
                        useRangeChunks = chunked,
                        rangeChunkSizeBytes = DEFAULT_RANGE_CHUNK_BYTES,
                        contentLengthBytes = format.contentLength,
                    )
                }

                for (format in streamingData.formats.orEmpty()) {
                    if (!isPlayableVideoFormat(format)) continue
                    val resolvedUrl = resolveFormatUrl(format, videoId) ?: continue
                    val height = format.height ?: parseHeightFromLabel(format.qualityLabel) ?: continue
                    candidates += ResolvedVideoStream(
                        quality = VideoQuality.fromHeight(height),
                        height = height,
                        width = format.width,
                        fps = format.fps,
                        mimeType = format.mimeType,
                        url = resolvedUrl,
                        headers = headers,
                        isProgressive = true,
                        bitrate = format.bitrate,
                        requireBoundedRange = bounded,
                        useRangeChunks = chunked,
                        rangeChunkSizeBytes = DEFAULT_RANGE_CHUNK_BYTES,
                        contentLengthBytes = format.contentLength,
                    )
                }

                val hlsUrl = streamingData.hlsManifestUrl?.takeIf { it.isNotBlank() }
                if (candidates.isEmpty() && hlsUrl != null) {
                    candidates += parseHlsPlaylistStreams(
                        InnerTubeXPlayer.VideoPlaybackData(
                            videoUrl = hlsUrl,
                            headers = headers,
                            videoWidth = null,
                            videoHeight = 720,
                            videoMimeType = "application/x-mpegURL",
                            videoBitrate = 0,
                            availableVideoHeights = emptyList(),
                            expiresInSeconds = DEFAULT_EXPIRES_SECONDS,
                            clientName = client.clientName,
                            requireBoundedRange = false,
                            useRangeChunks = false,
                            rangeChunkSizeBytes = 0L,
                            contentLengthBytes = null,
                            isHls = true,
                        )
                    )
                }

                val deduplicated = deduplicateByQuality(candidates)
                if (deduplicated.isEmpty()) continue

                val expiresSec = streamingData.expiresInSeconds
                    .toString()
                    .toIntOrNull()
                    ?.coerceAtLeast(120)
                    ?: DEFAULT_EXPIRES_SECONDS

                val streamSet = ResolvedVideoStreamSet(
                    videoId = videoId,
                    streams = deduplicated,
                    fetchedAtMs = System.currentTimeMillis(),
                    expiresInSeconds = expiresSec,
                )

                val maxHeight = deduplicated.maxOfOrNull { it.height } ?: 0
                if (maxHeight >= 720 || deduplicated.any { !it.isProgressive }) {
                    Timber.tag(TAG).d(
                        "Resolved ${deduplicated.size} fallback streams for $videoId via ${client.clientName} (max=${maxHeight}p)"
                    )
                    return streamSet
                } else if (bestFallbackSet == null || maxHeight > (bestFallbackSet.streams.maxOfOrNull { it.height } ?: 0)) {
                    bestFallbackSet = streamSet
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "Fallback client ${client.clientName} failed for $videoId")
            }
        }
        return bestFallbackSet
    }

    private fun extractViaNewPipe(videoId: String): ResolvedVideoStreamSet? {
        val npStreams = NewPipeExtractor.getVideoStreams(videoId)
        if (npStreams.isEmpty()) return null
        val mapped = deduplicateByQuality(
            npStreams.map { stream ->
                ResolvedVideoStream(
                    quality = VideoQuality.fromHeight(stream.height),
                    height = stream.height,
                    width = null,
                    fps = stream.fps,
                    mimeType = stream.mimeType,
                    url = stream.url,
                    headers = mapOf("User-Agent" to YouTubeClient.USER_AGENT_WEB),
                    isProgressive = !stream.isVideoOnly,
                    bitrate = stream.bitrate,
                )
            }
        )
        if (mapped.isEmpty()) return null
        return ResolvedVideoStreamSet(
            videoId = videoId,
            streams = mapped,
            fetchedAtMs = System.currentTimeMillis(),
            expiresInSeconds = DEFAULT_EXPIRES_SECONDS,
        )
    }

    fun selectStream(
        streamSet: ResolvedVideoStreamSet,
        preference: VideoQuality,
        isWifi: Boolean,
    ): ResolvedVideoStream? {
        val streams = streamSet.streams.filter { it.url.isNotBlank() }
        if (streams.isEmpty()) return null

        val targetHeight = preference.height ?: if (isWifi) 1080 else 480
        streams.firstOrNull { it.quality == preference && preference != VideoQuality.AUTO }?.let { return it }
        streams.filter { it.height <= targetHeight }.maxByOrNull { it.height }?.let { return it }
        return streams.minByOrNull { abs(it.height - targetHeight) }
    }

    fun isOnWifi(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val activeNetwork = cm.activeNetwork ?: return !cm.isActiveNetworkMetered
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return !cm.isActiveNetworkMetered
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            !cm.isActiveNetworkMetered
    }

    fun invalidate(videoId: String) {
        streamCache.remove(videoId)
    }

    fun clearCache() {
        streamCache.clear()
    }

    private fun isPlayableVideoFormat(format: PlayerResponse.StreamingData.Format): Boolean {
        val mime = format.mimeType
        if (!mime.startsWith("video/", ignoreCase = true)) return false
        return mime.contains("mp4", ignoreCase = true) || mime.contains("webm", ignoreCase = true)
    }

    private suspend fun resolveFormatUrl(
        format: PlayerResponse.StreamingData.Format,
        videoId: String,
    ): String? {
        val base = format.url?.takeIf { it.isNotBlank() } ?: run {
            val cipher = format.signatureCipher?.takeIf { it.isNotBlank() }
                ?: format.cipher?.takeIf { it.isNotBlank() }
                ?: return null
            runCatching { CipherDeobfuscator.deobfuscateStreamUrl(cipher, videoId) }.getOrNull() ?: return null
        }

        return if (base.contains("n=")) {
            runCatching { EjsNTransformSolver.transformNParamInUrl(base) }.getOrDefault(base)
        } else {
            base
        }
    }

    private fun deduplicateByQuality(streams: List<ResolvedVideoStream>): List<ResolvedVideoStream> =
        streams
            .groupBy { it.quality }
            .values
            .mapNotNull { group -> group.maxByOrNull { streamPreferenceScore(it) } }
            .sortedByDescending { it.height }

    private fun streamPreferenceScore(stream: ResolvedVideoStream): Int {
        var score = if (stream.url.isNotBlank()) 10_000 else 0
        val mimeLower = stream.mimeType.lowercase()
        score += when {
            mimeLower.contains("avc1") || (mimeLower.contains("mp4") && !mimeLower.contains("av01")) -> 400
            mimeLower.contains("vp9") || mimeLower.contains("vp09") -> 300
            mimeLower.contains("av01") -> 150
            else -> 100
        }
        if (!stream.isProgressive) score += 80
        score += (stream.fps ?: 30).coerceAtMost(60)
        score += (stream.bitrate / 500_000).coerceAtMost(30)
        return score
    }

    private fun buildHeadersForClient(client: YouTubeClient): Map<String, String> = buildMap {
        put("User-Agent", client.userAgent)
        when (client.clientName) {
            "WEB_REMIX" -> {
                put("Origin", YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
                put("Referer", YouTubeClient.REFERER_YOUTUBE_MUSIC)
            }
            "WEB", "WEB_EMBEDDED_PLAYER" -> {
                put("Origin", YouTubeClient.ORIGIN_YOUTUBE)
                put("Referer", YouTubeClient.REFERER_YOUTUBE)
            }
        }
    }

    private fun parseHeightFromLabel(label: String?): Int? {
        if (label.isNullOrBlank()) return null
        val match = Regex("""(\d{3,4})p""").find(label) ?: return null
        return match.groupValues[1].toIntOrNull()
    }
}
