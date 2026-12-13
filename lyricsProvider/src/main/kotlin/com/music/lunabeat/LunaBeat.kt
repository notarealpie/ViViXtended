/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.lunabeat

import com.music.lyricsprovider.EngineSupport
import com.music.lyricsprovider.model.ProviderCandidate
import com.music.vivi.betterlyrics.TTMLParser
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.text.Normalizer

/**
 * LunaBeat TTML hub (GitHub Pages). A song index (manifest revision +
 * songs.json) is cached in memory; tracks must match title and artist
 * exactly after normalization, then their TTML file is converted to LRC.
 */
object LunaBeat {

    private const val BASE_URL = "https://2755337087.github.io/ttml-hub/"

    private val client by lazy { EngineSupport.httpClient() }
    private val throttle = EngineSupport.Throttle(500L)
    private val indexMutex = Mutex()

    @Volatile
    private var cachedSongs: List<Song>? = null

    @Volatile
    private var cachedRevision: String? = null

    private data class Song(
        val id: String,
        val title: String,
        val artists: List<String>,
        val album: String?,
        val path: String,
    )

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): Result<String> = runCatching {
        getCandidates(title, artist, durationSec, album).firstOrNull()?.lyrics
            ?: throw IllegalStateException("No LunaBeat lyrics")
    }

    suspend fun getCandidates(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<ProviderCandidate> {
        val songs = ensureIndex() ?: return emptyList()
        val matches = searchIndex(songs, title, artist)
        val results = mutableListOf<ProviderCandidate>()
        for (song in matches) {
            if (results.size >= 5) break
            val ttml = fetchText(BASE_URL + song.path.trimStart('/')) ?: continue
            val lrc = runCatching { TTMLParser.toLRC(TTMLParser.parseTTML(ttml)) }
                .getOrNull()?.takeIf { it.isNotBlank() } ?: continue
            results.add(
                ProviderCandidate(
                    lyrics = lrc,
                    sourceTitle = song.title,
                    sourceArtist = song.artists.firstOrNull().orEmpty(),
                    sourceDurationSec = 0,
                    sourceAlbum = song.album,
                )
            )
        }
        return results
    }

    private fun normalize(value: String?): String {
        if (value.isNullOrEmpty()) return ""
        return Normalizer.normalize(value, Normalizer.Form.NFKC)
            .lowercase()
            .replace(Regex("[\\s·・.\\-_]"), "")
    }

    private fun searchIndex(songs: List<Song>, title: String, artist: String): List<Song> {
        val normalizedTitle = normalize(title)
        if (normalizedTitle.isEmpty()) return emptyList()
        val candidateArtists = buildSet {
            val full = normalize(artist)
            if (full.isNotEmpty()) add(full)
            val clean = normalize(EngineSupport.cleanArtist(artist))
            if (clean.isNotEmpty()) add(clean)
            artist.split(Regex("\\s*(?:,|&|/|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bwith\\b)\\s*", RegexOption.IGNORE_CASE))
                .map { normalize(it) }
                .filter { it.isNotEmpty() }
                .forEach { add(it) }
        }
        if (candidateArtists.isEmpty()) return emptyList()
        return songs.filter { song ->
            normalize(song.title) == normalizedTitle &&
                song.artists.any { a ->
                    val norm = normalize(a)
                    norm.isNotEmpty() && norm in candidateArtists
                }
        }
    }

    private suspend fun ensureIndex(): List<Song>? {
        cachedSongs?.let { return it }
        return indexMutex.withLock {
            cachedSongs?.let { return@withLock it }
            val manifestText = fetchText(BASE_URL + "api/v1/manifest.json") ?: return@withLock null
            val revision = runCatching { JSONObject(manifestText) }.getOrNull()
                ?.optString("revision", "")?.takeIf { it.isNotEmpty() }
            if (revision != null && revision == cachedRevision) {
                return@withLock cachedSongs
            }
            val songs = fetchSongIndex() ?: return@withLock null
            if (songs.isEmpty()) return@withLock null
            cachedSongs = songs
            cachedRevision = revision
            songs
        }
    }

    private suspend fun fetchSongIndex(): List<Song>? {
        val text = fetchText(BASE_URL + "api/v1/songs.json") ?: return null
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val array = root.optJSONArray("songs") ?: return null
        val result = mutableListOf<Song>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id", "")
            val title = obj.optString("title", "")
            val path = obj.optString("path", "")
            if (id.isEmpty() || title.isEmpty() || path.isEmpty()) continue
            val artistsArray = obj.optJSONArray("artists")
            val artists = mutableListOf<String>()
            if (artistsArray != null) {
                for (a in 0 until artistsArray.length()) {
                    artists.add(artistsArray.optString(a, ""))
                }
            }
            result.add(
                Song(
                    id = id,
                    title = title,
                    artists = artists,
                    album = obj.optString("album", "").ifBlank { null },
                    path = path,
                )
            )
        }
        return result
    }

    private suspend fun fetchText(url: String): String? {
        throttle.await()
        return EngineSupport.getText(client, url)
    }
}
