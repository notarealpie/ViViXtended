/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.lyricsprovider

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicLong

/**
 * Shared helpers for the lyrics provider engines in this module:
 * HTTP client factory, request throttling, LRC formatting, and the
 * evidence scorer used to gate/sort search results inside engines.
 */
object EngineSupport {

    fun httpClient(): HttpClient = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(Json { isLenient = true; ignoreUnknownKeys = true })
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 5000
            requestTimeoutMillis = 10000
            socketTimeoutMillis = 10000
        }
        expectSuccess = false
    }

    suspend fun getText(
        client: HttpClient,
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): String? {
        val response = client.get(url) {
            headers.forEach { (k, v) -> header(k, v) }
        }
        return if (response.status.value == 200) response.bodyAsText() else null
    }

    suspend fun getBytes(
        client: HttpClient,
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): ByteArray? {
        val response = client.get(url) {
            headers.forEach { (k, v) -> header(k, v) }
        }
        return if (response.status.value == 200) response.bodyAsBytes() else null
    }

    suspend fun postText(
        client: HttpClient,
        url: String,
        body: String,
        contentType: ContentType = ContentType.Application.FormUrlEncoded,
        headers: Map<String, String> = emptyMap(),
    ): String? {
        val response = client.post(url) {
            headers.forEach { (k, v) -> header(k, v) }
            contentType(contentType)
            setBody(body)
        }
        return if (response.status.value == 200) response.bodyAsText() else null
    }

    fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    /** Minimum spacing between requests to the same provider. */
    class Throttle(private val intervalMs: Long) {
        private val last = AtomicLong(0)

        suspend fun await() {
            val wait = synchronized(last) {
                val now = System.currentTimeMillis()
                val earliest = last.get() + intervalMs
                val w = (earliest - now).coerceAtLeast(0L)
                last.set(maxOf(now, earliest))
                w
            }
            if (wait > 0) delay(wait)
        }
    }

    fun lrcTimestamp(ms: Long, word: Boolean = false): String {
        val clamped = ms.coerceAtLeast(0L)
        val minutes = clamped / 60000L
        val seconds = (clamped % 60000L) / 1000L
        val centis = (clamped % 1000L) / 10L
        val core = "%02d:%02d.%02d".format(minutes, seconds, centis)
        return if (word) "<$core>" else "[$core]"
    }

    private val TIMESTAMP_REGEX =
        Regex("""\[(\d+):(\d+)[:.](\d+)\]|<(\d+):(\d+)[:.](\d+)>""")

    /** Shifts every `[mm:ss.xx]` / `<mm:ss.xx>` timestamp by [offsetMs] (clamped at 0). */
    fun shiftLrcTimestamps(text: String, offsetMs: Long): String {
        if (offsetMs == 0L) return text
        fun parseMs(min: String, sec: String, frac: String): Long {
            val fracMs = frac.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
            return (min.toLongOrNull() ?: 0L) * 60000L +
                (sec.toLongOrNull() ?: 0L) * 1000L + fracMs
        }
        return TIMESTAMP_REGEX.replace(text) { match ->
            val isWord = match.groupValues[4].isNotEmpty()
            val shifted = if (isWord) {
                parseMs(match.groupValues[4], match.groupValues[5], match.groupValues[6]) + offsetMs
            } else {
                parseMs(match.groupValues[1], match.groupValues[2], match.groupValues[3]) + offsetMs
            }
            lrcTimestamp(shifted.coerceAtLeast(0L), word = isWord)
        }
    }

    fun decodeHtmlEntities(text: String): String {
        val numeric = Regex("&#x([0-9a-fA-F]+);|&#(\\d+);")
        val decoded = numeric.replace(text) { match ->
            val codePoint = match.groupValues[1].let {
                if (it.isNotEmpty()) it.toIntOrNull(16) else match.groupValues[2].toIntOrNull()
            }
            if (codePoint != null && codePoint in 0..0x10FFFF) {
                String(Character.toChars(codePoint))
            } else {
                match.value
            }
        }
        return decoded
            .replace("&nbsp;", "\u00A0")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
    }

    /** First artist of a combined artist string (splits feat./&/, etc.). */
    fun cleanArtist(raw: String): String =
        raw.split(Regex("\\s*(?:,|&|/|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bwith\\b)\\s*", RegexOption.IGNORE_CASE))
            .firstOrNull()?.trim().orEmpty()

    private fun normalize(text: String?): String =
        text.orEmpty()
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N} ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /**
     * Search-result evidence score on the shared scale (max 8):
     * title 2 + artist 3 + duration 2 + album 1. Used inside engines to
     * gate/sort search hits before fetching their lyrics.
     */
    fun evidenceScore(
        queryTitle: String,
        queryArtist: String,
        queryDurationSec: Int,
        queryAlbum: String?,
        title: String?,
        artist: String?,
        durationSec: Int,
        album: String? = null,
    ): Int {
        val qTitle = normalize(queryTitle)
        val sTitle = normalize(title)
        val titleScore = when {
            qTitle.isEmpty() || sTitle.isEmpty() -> 0
            qTitle == sTitle || qTitle.contains(sTitle) || sTitle.contains(qTitle) -> 2
            else -> {
                val qTokens = qTitle.split(" ").toSet()
                val sTokens = sTitle.split(" ").toSet()
                val union = qTokens.union(sTokens).size
                if (union > 0 && qTokens.intersect(sTokens).size.toFloat() / union >= 0.35f) 1 else 0
            }
        }
        val qArtist = normalize(queryArtist)
        val sArtist = normalize(artist)
        val artistScore = when {
            qArtist.isEmpty() || sArtist.isEmpty() -> 0
            qArtist == sArtist || qArtist.contains(sArtist) || sArtist.contains(qArtist) -> 3
            else -> {
                val qTokens = qArtist.split(" ").toSet()
                val sTokens = sArtist.split(" ").toSet()
                if (qTokens.intersect(sTokens).isNotEmpty()) 1 else 0
            }
        }
        val durationScore = when {
            queryDurationSec <= 0 || durationSec <= 0 -> 0
            kotlin.math.abs(queryDurationSec - durationSec) <= 2 -> 2
            kotlin.math.abs(queryDurationSec - durationSec) <= 5 -> 1
            else -> 0
        }
        val qAlbum = normalize(queryAlbum)
        val sAlbum = normalize(album)
        val albumScore = if (qAlbum.isNotEmpty() && sAlbum.isNotEmpty() &&
            (qAlbum == sAlbum || qAlbum.contains(sAlbum) || sAlbum.contains(qAlbum))
        ) 1 else 0
        return titleScore + artistScore + durationScore + albumScore
    }
}
