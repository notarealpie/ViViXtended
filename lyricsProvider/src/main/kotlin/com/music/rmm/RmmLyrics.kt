/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.rmm

import com.music.lyricsprovider.EngineSupport
import com.music.lyricsprovider.model.ProviderCandidate
import com.music.vivi.betterlyrics.TTMLParser
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject

/**
 * RMM Revival (SpicyLyrics) lyrics. Tracks are found through the public
 * iTunes Search API (no token needed), then lyrics are fetched from
 * lyrics.rmmreviv.al by iTunes track id: TTML first, then line-level
 * timings, then synced LRC, then plain text.
 */
object RmmLyrics {

    private const val RMM_LYRICS_URL = "https://lyrics.rmmreviv.al/lyrics?id="
    private const val ITUNES_SEARCH_URL = "https://itunes.apple.com/search"

    private val client by lazy { EngineSupport.httpClient() }

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): Result<String> = runCatching {
        getCandidates(title, artist, durationSec, album).firstOrNull()?.lyrics
            ?: throw IllegalStateException("No RMM lyrics")
    }

    suspend fun getCandidates(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<ProviderCandidate> {
        val hits = searchItunes(title, artist, durationSec, album)
        if (hits.isEmpty()) return emptyList()
        return coroutineScope {
            hits.map { hit ->
                async {
                    val root = fetchRmmJson(hit.trackId) ?: return@async null
                    val lyrics = buildLyrics(root) ?: return@async null
                    ProviderCandidate(
                        lyrics = lyrics,
                        sourceTitle = hit.title,
                        sourceArtist = hit.artist,
                        sourceDurationSec = hit.durationSec,
                        sourceAlbum = hit.album,
                    )
                }
            }.awaitAll().filterNotNull()
        }
    }

    private data class ITunesHit(
        val trackId: Long,
        val title: String,
        val artist: String,
        val album: String?,
        val durationSec: Int,
        val score: Int,
        val exact: Boolean,
    )

    private suspend fun searchItunes(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<ITunesHit> {
        val term = EngineSupport.encode("$title $artist")
        val url = "$ITUNES_SEARCH_URL?term=$term&entity=song&limit=5"
        val text = EngineSupport.getText(client, url) ?: return emptyList()
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
        val results = root.optJSONArray("results") ?: return emptyList()

        val lowerTitle = title.lowercase().trim()
        val lowerArtist = artist.lowercase().trim()
        val scored = mutableListOf<ITunesHit>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val trackId = item.optLong("trackId", 0L)
            if (trackId == 0L) continue
            val itemTitle = item.optString("trackName", "")
            val itemArtist = item.optString("artistName", "")
            val itemDuration = (item.optLong("trackTimeMillis", 0L) / 1000L).toInt()
            val score = EngineSupport.evidenceScore(
                title, artist, durationSec, album,
                itemTitle, itemArtist, itemDuration, item.optString("collectionName", "").ifBlank { null },
            )
            if (score < 2) continue
            val exact = lowerTitle.isNotEmpty() && lowerArtist.isNotEmpty() &&
                itemTitle.lowercase().contains(lowerTitle) &&
                itemArtist.lowercase().contains(lowerArtist)
            scored.add(
                ITunesHit(
                    trackId = trackId,
                    title = itemTitle,
                    artist = itemArtist,
                    album = item.optString("collectionName", "").ifBlank { null },
                    durationSec = itemDuration,
                    score = score,
                    exact = exact,
                )
            )
        }
        return scored
            .sortedWith(
                compareByDescending<ITunesHit> { it.exact }
                    .thenByDescending { it.score }
                    .thenBy { if (durationSec > 0) kotlin.math.abs(it.durationSec - durationSec) else 0 }
            )
            .take(3)
    }

    private suspend fun fetchRmmJson(trackId: Long): JSONObject? {
        val text = EngineSupport.getText(
            client,
            RMM_LYRICS_URL + trackId,
            mapOf("Accept" to "application/json"),
        ) ?: return null
        return runCatching { JSONObject(text) }.getOrNull()
    }

    private fun buildLyrics(root: JSONObject): String? {
        if (!root.optBoolean("hasLyrics", false)) return null

        val ttml = root.optString("ttml", "")
        if (ttml.isNotBlank()) {
            val parsed = runCatching { TTMLParser.toLRC(TTMLParser.parseTTML(ttml)) }.getOrNull()
            if (!parsed.isNullOrBlank()) return parsed
        }

        val lineLyrics = root.optJSONArray("lineLyrics")
        if (lineLyrics != null && lineLyrics.length() > 0) {
            val lines = mutableListOf<String>()
            for (i in 0 until lineLyrics.length()) {
                val entry = lineLyrics.optJSONObject(i) ?: continue
                val text = entry.optString("text", "").trim()
                if (text.isEmpty()) continue
                val seconds = entry.optDouble("time", -1.0)
                if (seconds < 0) continue
                val ts = EngineSupport.lrcTimestamp((seconds * 1000).toLong().coerceAtLeast(0L))
                lines.add("$ts$text")
            }
            if (lines.isNotEmpty()) return lines.joinToString("\n")
        }

        val synced = root.optString("syncedLyrics", "")
        if (synced.isNotBlank()) return synced

        val plain = root.optString("lyrics", "")
        return plain.takeIf { it.isNotBlank() }
    }
}
