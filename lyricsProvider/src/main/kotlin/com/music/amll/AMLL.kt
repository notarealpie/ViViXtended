/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.amll

import com.music.lyricsprovider.EngineSupport
import com.music.lyricsprovider.model.ProviderCandidate
import com.music.vivi.betterlyrics.TTMLParser
import org.json.JSONObject

/**
 * AMLL lyrics API (api.amll.dev). Search by music/artist/album name, then
 * fetch the best match as TTML and convert it to word-synced LRC with the
 * shared TTML parser.
 */
object AMLL {

    private const val BASE_URL = "https://api.amll.dev/v1/lyrics"

    private val client by lazy { EngineSupport.httpClient() }
    private val throttle = EngineSupport.Throttle(500L)

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): Result<String> = runCatching {
        getCandidates(title, artist, durationSec, album).firstOrNull()?.lyrics
            ?: throw IllegalStateException("No AMLL lyrics")
    }

    suspend fun getCandidates(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<ProviderCandidate> {
        if (title.isBlank() || artist.isBlank()) return emptyList()
        val cleanArtist = EngineSupport.cleanArtist(artist).ifBlank { artist.trim() }
        val attempts = mutableListOf(
            Triple(title.trim(), cleanArtist, album?.takeIf { it.isNotBlank() }),
            Triple(title.trim(), cleanArtist, null),
        )
        if (!artist.trim().equals(cleanArtist, ignoreCase = true)) {
            attempts.add(Triple(title.trim(), artist.trim(), null))
        }
        for ((searchTitle, searchArtist, searchAlbum) in attempts.distinct()) {
            val best = searchBest(searchTitle, searchArtist, searchAlbum) ?: continue
            val lyricId = best.optLong("id", -1L)
            if (lyricId < 0) continue
            val lyrics = fetchTtmlAsLrc(lyricId) ?: continue
            return listOf(
                ProviderCandidate(
                    lyrics = lyrics,
                    sourceTitle = best.optJSONArray("musicNames")?.optString(0)?.ifBlank { null },
                    sourceArtist = best.optJSONArray("artistNames")?.optString(0)?.ifBlank { null },
                    sourceDurationSec = 0,
                    sourceAlbum = searchAlbum,
                )
            )
        }
        return emptyList()
    }

    private suspend fun fetchTtmlAsLrc(lyricId: Long): String? {
        throttle.await()
        val text = EngineSupport.getText(client, "$BASE_URL/get?id=$lyricId&format=ttml")
            ?: return null
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val data = root.optJSONObject("data") ?: return null
        val ttml = data.optString("lyrics", "")
        if (ttml.isBlank()) return null
        return runCatching { TTMLParser.toLRC(TTMLParser.parseTTML(ttml)) }
            .getOrNull()?.takeIf { it.isNotBlank() }
    }

    private suspend fun searchBest(title: String, artist: String, album: String?): JSONObject? {
        throttle.await()
        var url = "$BASE_URL/search?musicName=${EngineSupport.encode(title)}" +
            "&artistName=${EngineSupport.encode(artist)}"
        if (!album.isNullOrBlank()) {
            url += "&albumName=${EngineSupport.encode(album)}"
        }
        val text = EngineSupport.getText(client, url) ?: return null
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val data = root.optJSONObject("data") ?: return null
        val items = data.optJSONArray("items") ?: return null
        if (items.length() == 0) return null
        val best = items.optJSONObject(0) ?: return null
        return best.takeIf { it.optLong("id", -1L) >= 0 }
    }
}
