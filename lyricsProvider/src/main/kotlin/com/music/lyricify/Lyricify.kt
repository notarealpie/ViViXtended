/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.lyricify

import com.music.lyricsprovider.EngineSupport
import com.music.lyricsprovider.model.ProviderCandidate
import org.json.JSONObject
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * Lyricify lyrics. The track is first resolved to an ISRC (via lrc.red with
 * MusicBrainz fallback), then lyrics are fetched from the Lyricify mobile API
 * (line timings `[start,end]text`, or syllable timings
 * `word(start,duration)` when the payload carries the AppleSyllable tag).
 * Translations are not ported.
 */
object Lyricify {

    private const val API_BASE = "https://api.lyricify.app/lyrics/get/mobile/new"
    private const val LRC_RED_API_URL = "https://lrc.red/api/v1"
    private const val MUSICBRAINZ_URL = "https://musicbrainz.org/ws/2/recording/"

    private const val CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/127.0.0.0 Safari/537.36"

    private val client by lazy { EngineSupport.httpClient() }
    private val throttle = EngineSupport.Throttle(500L)

    private data class Resolved(
        val isrcs: List<String>,
        val title: String?,
        val artist: String?,
        val album: String?,
        val durationSec: Int,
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
            ?: resolveIsrcs(title, artist, durationSec, album)?.also { resolvedCache[cacheKey] = it }
            ?: return emptyList()

        for (isrc in resolved.isrcs.take(2)) {
            val username = generateUsername()
            val isrcParam = Base64.getEncoder().encodeToString(isrc.toByteArray(Charsets.UTF_8))
            val url = "$API_BASE?username=$username&isrc=${EngineSupport.encode(isrcParam)}"
            throttle.await()
            val text = EngineSupport.getText(
                client, url,
                mapOf("User-Agent" to CHROME_UA, "Accept" to "application/json"),
            ) ?: continue
            val response = runCatching { JSONObject(text) }.getOrNull() ?: continue
            if (response.optBoolean("isInstrumental", false)) continue
            val lyricText = response.optString("text", "")
            if (lyricText.isBlank()) continue
            val offsetMs = response.optInt("offset", 0).toLong()

            val converted = if (lyricText.contains("[from:AppleSyllable]")) {
                parseSyllable(lyricText, offsetMs)
            } else {
                parseLines(lyricText, offsetMs)
            } ?: continue

            return listOf(
                ProviderCandidate(
                    lyrics = converted,
                    sourceTitle = resolved.title,
                    sourceArtist = resolved.artist,
                    sourceDurationSec = resolved.durationSec,
                    sourceAlbum = resolved.album ?: album,
                )
            )
        }
        return emptyList()
    }

    private suspend fun resolveIsrcs(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): Resolved? =
        resolveFromLrcRed(title, artist, durationSec, album)
            ?: resolveFromMusicBrainz(title, artist, durationSec, album)

    private suspend fun resolveFromLrcRed(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): Resolved? {
        throttle.await()
        val cleanArtist = EngineSupport.cleanArtist(artist).ifBlank { artist.trim() }
        var url = "$LRC_RED_API_URL?track=${EngineSupport.encode(title.trim())}&artist=${EngineSupport.encode(cleanArtist)}"
        if (durationSec > 0) url += "&duration=$durationSec"
        if (!album.isNullOrBlank()) url += "&album=${EngineSupport.encode(album.trim())}"
        val text = EngineSupport.getText(
            client, url,
            mapOf("Accept" to "application/json"),
        ) ?: return null
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val results = root.optJSONArray("results") ?: return null
        data class Hit(val isrc: String, val title: String?, val artist: String?, val album: String?, val dur: Int, val score: Int)
        val hits = mutableListOf<Hit>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val isrc = item.optString("isrc", "").trim()
            if (isrc.isEmpty()) continue
            val hitTitle = item.optString("track_name", "").ifBlank { null }
            val hitArtist = item.optString("artist_name", "").ifBlank { null }
            val hitAlbum = item.optString("album_name", "").ifBlank { null }
            val hitDur = item.optInt("duration", 0)
            val score = EngineSupport.evidenceScore(
                title, artist, durationSec, album,
                hitTitle, hitArtist, hitDur, hitAlbum,
            )
            hits.add(Hit(isrc, hitTitle, hitArtist, hitAlbum, hitDur, score))
        }
        if (hits.isEmpty()) return null
        val sorted = hits.sortedByDescending { it.score }
        val gated = sorted.filter { it.score >= 2 }.ifEmpty { sorted.take(1) }
        val distinctIsrcs = gated.map { it.isrc }.distinct()
        val top = gated.first()
        return Resolved(distinctIsrcs, top.title, top.artist, top.album, top.dur)
    }

    private suspend fun resolveFromMusicBrainz(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): Resolved? {
        throttle.await()
        val cleanArtist = EngineSupport.cleanArtist(artist).ifBlank { artist.trim() }
        val query = "recording:\"${title.trim()}\" AND artist:\"$cleanArtist\""
        val url = "$MUSICBRAINZ_URL?query=${EngineSupport.encode(query)}&fmt=json&limit=3"
        val text = EngineSupport.getText(
            client, url,
            mapOf(
                "Accept" to "application/json",
                "User-Agent" to "ViViMusic/1.0 (https://github.com/vivizzz007/vivi-music)",
            ),
        ) ?: return null
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val recordings = root.optJSONArray("recordings") ?: return null
        for (i in 0 until recordings.length()) {
            val rec = recordings.optJSONObject(i) ?: continue
            val isrcsArr = rec.optJSONArray("isrcs") ?: continue
            val isrcs = (0 until isrcsArr.length())
                .mapNotNull { isrcsArr.optString(it, "").trim().takeIf { s -> s.isNotEmpty() } }
            if (isrcs.isEmpty()) continue
            val hitTitle = rec.optString("title", "").ifBlank { null }
            val hitArtist = rec.optJSONArray("artist-credit")?.optJSONObject(0)
                ?.optString("name", "")?.ifBlank { null }
            val hitDur = (rec.optLong("length", 0L) / 1000L).toInt()
            if (EngineSupport.evidenceScore(title, artist, durationSec, album, hitTitle, hitArtist, hitDur) >= 2) {
                return Resolved(isrcs, hitTitle, hitArtist, null, hitDur)
            }
        }
        return null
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
