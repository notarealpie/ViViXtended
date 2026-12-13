/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.lyricify

import com.music.lyricsprovider.EngineSupport
import com.music.lyricsprovider.model.ProviderCandidate
import io.ktor.http.ContentType
import org.json.JSONObject
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * Lyricify lyrics. The track is first resolved to an ISRC through
 * credits.fm, then lyrics are fetched from the Lyricify mobile API
 * (line timings `[start,end]text`, or syllable timings
 * `word(start,duration)` when the payload carries the AppleSyllable tag).
 * Translations are not ported.
 */
object Lyricify {

    private const val API_BASE = "https://api.lyricify.app/lyrics/get/mobile/new"
    private const val CREDITS_RESOLVE_URL = "https://api.credits.fm/v1/resolve/track"

    private const val CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/127.0.0.0 Safari/537.36"

    private val client by lazy { EngineSupport.httpClient() }
    private val throttle = EngineSupport.Throttle(500L)

    private data class Resolved(
        val isrc: String,
        val titles: List<String>,
        val artists: List<String>,
    )

    private val resolvedCache = ConcurrentHashMap<String, Resolved>()

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): Result<String> = runCatching {
        getCandidates(title, artist, durationSec, album).firstOrNull()?.lyrics
            ?: throw IllegalStateException("No Lyricify lyrics")
    }

    suspend fun getCandidates(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<ProviderCandidate> {
        if (title.isBlank() || artist.isBlank()) return emptyList()
        val cacheKey = "${title.lowercase()}|${artist.lowercase()}"
        val resolved = resolvedCache[cacheKey]
            ?: resolveFromCreditsFm(title, artist)?.also { resolvedCache[cacheKey] = it }
            ?: return emptyList()

        val username = generateUsername()
        val isrcParam = Base64.getEncoder().encodeToString(resolved.isrc.toByteArray(Charsets.UTF_8))
        val url = "$API_BASE?username=$username&isrc=${EngineSupport.encode(isrcParam)}"
        throttle.await()
        val text = EngineSupport.getText(
            client, url,
            mapOf("User-Agent" to CHROME_UA, "Accept" to "application/json"),
        ) ?: return emptyList()
        val response = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
        if (response.optBoolean("isInstrumental", false)) return emptyList()
        val lyricText = response.optString("text", "")
        if (lyricText.isBlank()) return emptyList()
        val offsetMs = response.optInt("offset", 0).toLong()

        val converted = if (lyricText.contains("[from:AppleSyllable]")) {
            parseSyllable(lyricText, offsetMs)
        } else {
            parseLines(lyricText, offsetMs)
        } ?: return emptyList()

        return listOf(
            ProviderCandidate(
                lyrics = converted,
                sourceTitle = resolved.titles.firstOrNull(),
                sourceArtist = resolved.artists.firstOrNull(),
                sourceDurationSec = 0,
                sourceAlbum = album,
            )
        )
    }

    private suspend fun resolveFromCreditsFm(title: String, artist: String): Resolved? {
        throttle.await()
        val body = JSONObject().put("name", title).put("artist", artist).toString()
        val text = EngineSupport.postText(
            client, CREDITS_RESOLVE_URL, body,
            contentType = ContentType.Application.Json,
            headers = mapOf(
                "Accept" to "application/json",
                "User-Agent" to CHROME_UA,
            ),
        ) ?: return null
        val response = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val isrc = response.optString("isrc", "")
        if (isrc.isEmpty()) return null
        val titles = mutableListOf<String>()
        response.optString("recording_title", "").takeIf { it.isNotEmpty() }?.let { titles.add(it) }
        response.optString("song_title", "").takeIf { it.isNotEmpty() && it !in titles }?.let { titles.add(it) }
        val artists = mutableListOf<String>()
        response.optJSONArray("artist_names")?.let { array ->
            for (i in 0 until array.length()) {
                array.optString(i, "").takeIf { it.isNotEmpty() }?.let { artists.add(it) }
            }
        }
        return Resolved(isrc, titles, artists)
    }

    private fun generateUsername(): String {
        val length = 5 + Random.nextInt(8)
        return buildString(length) {
            repeat(length) { append('a' + Random.nextInt(26)) }
        }
    }

    /** `[startMs,endMs]text` lines → standard LRC. */
    private fun parseLines(text: String, offsetMs: Long): String? {
        val lineRegex = Regex("^\\[(\\d+),(\\d+)](.*)$")
        val out = mutableListOf<Pair<Long, String>>()
        for (rawLine in text.split(Regex("\\r?\\n"))) {
            val match = lineRegex.matchEntire(rawLine.trim()) ?: continue
            val body = match.groupValues[3].trim()
            if (body.isEmpty()) continue
            val start = (match.groupValues[1].toLongOrNull() ?: continue) + offsetMs
            out.add(start.coerceAtLeast(0L) to body)
        }
        if (out.isEmpty()) return null
        return out.sortedBy { it.first }
            .joinToString("\n") { EngineSupport.lrcTimestamp(it.first) + it.second }
    }

    /** Syllable format: `word(startMs,durationMs)` tokens per line → rich-sync LRC. */
    private fun parseSyllable(text: String, offsetMs: Long): String? {
        val wordRegex = Regex("([^(]+)\\((\\d+),(\\d+)\\)")
        val out = mutableListOf<String>()
        for (rawLine in text.split(Regex("\\r?\\n"))) {
            var body = rawLine.trim()
            if (body.startsWith("[")) {
                val close = body.indexOf(']')
                if (close > 0) body = body.substring(close + 1)
            }
            val words = wordRegex.findAll(body).mapNotNull { match ->
                val wordText = match.groupValues[1]
                val start = (match.groupValues[2].toLongOrNull() ?: return@mapNotNull null) + offsetMs
                start.coerceAtLeast(0L) to wordText
            }.toList()
            if (words.isEmpty()) continue
            val head = EngineSupport.lrcTimestamp(words.first().first)
            val rendered = words.joinToString("") { (start, wordText) ->
                "<${EngineSupport.lrcTimestamp(start).removeSurrounding("[", "]")}>$wordText"
            }
            out.add(head + rendered)
        }
        return out.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }
}
