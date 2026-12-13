/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.simpmusic

import com.music.lyricsprovider.EngineSupport
import com.music.lyricsprovider.model.ProviderCandidate
import org.json.JSONArray
import org.json.JSONObject

/**
 * SimpMusic lyrics API (api-lyrics.simpmusic.org). Primary lookup is by
 * YouTube video id (every entry the API has for the video, best-voted
 * first); title/artist search is the fallback for custom searches.
 */
object SimpMusic {

    private const val BASE_URL = "https://api-lyrics.simpmusic.org/v1/"

    private val client by lazy { EngineSupport.httpClient() }

    private val headers = mapOf(
        "User-Agent" to "SimpMusicLyrics/1.0",
        "Accept" to "application/json",
    )

    suspend fun getLyrics(videoId: String): Result<String> = runCatching {
        getVideoCandidates(videoId).firstOrNull()?.lyrics
            ?: throw IllegalStateException("No SimpMusic lyrics")
    }

    suspend fun getCandidates(
        videoId: String,
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<ProviderCandidate> {
        if (videoId.isNotBlank()) {
            val byVideo = getVideoCandidates(videoId)
            if (byVideo.isNotEmpty()) return byVideo
        }
        return searchCandidates(title, artist, durationSec, album)
    }

    private suspend fun getVideoCandidates(videoId: String): List<ProviderCandidate> {
        val entries = fetchEntries(videoId) ?: return emptyList()
        val parsed = mutableListOf<Pair<Int, String>>()
        for (i in 0 until entries.length()) {
            val entry = entries.optJSONObject(i) ?: continue
            val lyrics = parseEntry(entry) ?: continue
            if (lyrics.isNotBlank()) parsed.add(entry.optInt("vote", 0) to lyrics)
        }
        return parsed
            .sortedByDescending { it.first }
            .map { ProviderCandidate(lyrics = it.second, videoIdKeyed = true) }
    }

    private suspend fun searchCandidates(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<ProviderCandidate> {
        if (title.isBlank() || artist.isBlank()) return emptyList()
        val hits = searchHits(title, artist, durationSec, album)
        val results = mutableListOf<ProviderCandidate>()
        for (hit in hits) {
            if (results.size >= 5) break
            val best = getVideoCandidates(hit.videoId).firstOrNull() ?: continue
            results.add(
                best.copy(
                    sourceTitle = hit.title,
                    sourceArtist = hit.artist,
                    sourceDurationSec = hit.durationSec,
                    sourceAlbum = album,
                    videoIdKeyed = false,
                )
            )
        }
        return results
    }

    private data class SearchHit(
        val videoId: String,
        val title: String,
        val artist: String,
        val durationSec: Int,
        val score: Int,
    )

    private suspend fun searchHits(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<SearchHit> {
        val query = EngineSupport.encode("$artist $title")
        val text = EngineSupport.getText(client, "${BASE_URL}search?q=$query&limit=10", headers)
            ?: return emptyList()
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
        if (!root.optBoolean("success", false)) return emptyList()
        val data = root.optJSONArray("data") ?: return emptyList()

        val scored = mutableListOf<SearchHit>()
        var fallback: SearchHit? = null
        for (i in 0 until data.length()) {
            val entry = data.optJSONObject(i) ?: continue
            val videoId = entry.optString("videoId", "")
            if (videoId.isEmpty()) continue
            val hitTitle = entry.optString("songTitle", "")
            val hitArtist = entry.optString("artistName", "")
            val hitDuration = entry.optInt("durationSeconds", 0)
            val score = EngineSupport.evidenceScore(
                title, artist, durationSec, album,
                hitTitle, hitArtist, hitDuration, null,
            )
            val hit = SearchHit(videoId, hitTitle, hitArtist, hitDuration, score)
            if (score >= LyricsRankingSoftMin) {
                scored.add(hit)
            } else if (fallback == null || score > fallback.score) {
                fallback = hit
            }
        }
        val gated = scored.sortedWith(
            compareByDescending<SearchHit> { it.score }
                .thenBy { if (durationSec > 0) kotlin.math.abs(it.durationSec - durationSec) else 0 }
        )
        return when {
            gated.isNotEmpty() -> gated.take(3)
            fallback != null -> listOf(fallback)
            else -> emptyList()
        }
    }

    private suspend fun fetchEntries(videoId: String): JSONArray? {
        val url = BASE_URL + EngineSupport.encode(videoId)
        val text = EngineSupport.getText(client, url, headers) ?: return null
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
        if (!root.optBoolean("success", false)) return null
        val data = root.optJSONArray("data")
        return data?.takeIf { it.length() > 0 }
    }

    private fun parseEntry(entry: JSONObject): String? {
        val rich = entry.optString("richSyncLyrics", "")
        if (rich.isNotBlank()) return sanitizeLrc(rich)
        val synced = entry.optString("syncedLyrics", "")
        if (synced.isNotBlank()) return sanitizeLrc(synced)
        val plain = entry.optString("plainLyric", "")
        return plain.takeIf { it.isNotBlank() }
    }

    /**
     * Removes the `[offset:]` tag (applying it to every timestamp instead),
     * decodes HTML entities, and folds runs of spaces like the source API's
     * own rendering does.
     */
    private fun sanitizeLrc(lrc: String): String {
        var offsetMs = 0L
        val kept = mutableListOf<String>()
        for (rawLine in lrc.split(Regex("\\r?\\n"))) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("[offset:", ignoreCase = true)) {
                val close = trimmed.indexOf(']')
                if (close > 0) {
                    val value = trimmed.substring(8, close).trim()
                    offsetMs = value.toDoubleOrNull()?.let { (it * 1000).toLong() } ?: 0L
                }
                continue
            }
            kept.add(rawLine)
        }
        val decoded = EngineSupport.decodeHtmlEntities(kept.joinToString("\n"))
        val folded = decoded.replace(Regex("[ \\t]{2,}"), " ").trim()
        return EngineSupport.shiftLrcTimestamps(folded, offsetMs)
    }

    private const val LyricsRankingSoftMin = 0
}
