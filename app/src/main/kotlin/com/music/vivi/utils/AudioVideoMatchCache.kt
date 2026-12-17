/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.utils

import android.content.Context
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_ATV
import com.music.vivi.models.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.io.File
import java.util.concurrent.ConcurrentHashMap

enum class MediaFormatMode {
    SONG,
    VIDEO,
}

/**
 * Bidirectional persistent JSON cache mapping studio songs <-> music videos in app cacheDir.
 * Keeps Room database schemas untouched while making repeat switches instant and automatic.
 */
object AudioVideoMatchCache {
    private const val TAG = "AudioVideoMatchCache"
    private const val CACHE_FILE_NAME = "audio_video_match_cache.json"
    private const val DEFAULT_VIDEO_TYPE = "MUSIC_VIDEO_TYPE_OMV"

    private data class CachedArtist(
        val id: String?,
        val name: String,
    )

    private data class CachedTrack(
        val id: String,
        val title: String,
        val artists: List<CachedArtist>,
        val duration: Int,
        val thumbnailUrl: String?,
        val albumId: String?,
        val albumTitle: String?,
        val explicit: Boolean,
        val musicVideoType: String?,
    ) {
        fun toMediaMetadata(mode: MediaFormatMode): MediaMetadata = MediaMetadata(
            id = id,
            title = title,
            artists = artists.map { MediaMetadata.Artist(id = it.id, name = it.name) },
            duration = duration,
            thumbnailUrl = thumbnailUrl,
            album = if (!albumId.isNullOrBlank()) {
                MediaMetadata.Album(id = albumId, title = albumTitle.orEmpty())
            } else {
                null
            },
            musicVideoType = when (mode) {
                MediaFormatMode.VIDEO -> musicVideoType?.takeIf { it != MUSIC_VIDEO_TYPE_ATV } ?: DEFAULT_VIDEO_TYPE
                MediaFormatMode.SONG -> MUSIC_VIDEO_TYPE_ATV
            },
            explicit = explicit,
        )

        fun toJson(): JSONObject = JSONObject().apply {
            put("id", id)
            put("title", title)
            put("duration", duration)
            if (thumbnailUrl != null) put("thumbnailUrl", thumbnailUrl)
            if (albumId != null) put("albumId", albumId)
            if (albumTitle != null) put("albumTitle", albumTitle)
            put("explicit", explicit)
            if (musicVideoType != null) put("musicVideoType", musicVideoType)
            val artistsArray = JSONArray()
            artists.forEach { artist ->
                artistsArray.put(
                    JSONObject().apply {
                        if (artist.id != null) put("id", artist.id)
                        put("name", artist.name)
                    }
                )
            }
            put("artists", artistsArray)
        }

        companion object {
            fun fromMediaMetadata(meta: MediaMetadata, mode: MediaFormatMode): CachedTrack = CachedTrack(
                id = meta.id,
                title = meta.title,
                artists = meta.artists.map { CachedArtist(id = it.id, name = it.name) },
                duration = meta.duration,
                thumbnailUrl = meta.thumbnailUrl,
                albumId = meta.album?.id,
                albumTitle = meta.album?.title,
                explicit = meta.explicit,
                musicVideoType = when (mode) {
                    MediaFormatMode.VIDEO -> meta.musicVideoType?.takeIf { it != MUSIC_VIDEO_TYPE_ATV } ?: DEFAULT_VIDEO_TYPE
                    MediaFormatMode.SONG -> MUSIC_VIDEO_TYPE_ATV
                },
            )

            fun fromJson(json: JSONObject): CachedTrack? {
                val id = json.optString("id").takeIf { it.isNotBlank() } ?: return null
                val title = json.optString("title").takeIf { it.isNotBlank() } ?: return null
                val artistsArray = json.optJSONArray("artists")
                val artists = buildList {
                    if (artistsArray != null) {
                        for (i in 0 until artistsArray.length()) {
                            val obj = artistsArray.optJSONObject(i) ?: continue
                            val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                            val artistId = obj.optString("id").takeIf { it.isNotBlank() }
                            add(CachedArtist(id = artistId, name = name))
                        }
                    }
                }
                return CachedTrack(
                    id = id,
                    title = title,
                    artists = artists,
                    duration = json.optInt("duration", -1),
                    thumbnailUrl = json.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                    albumId = json.optString("albumId").takeIf { it.isNotBlank() },
                    albumTitle = json.optString("albumTitle").takeIf { it.isNotBlank() },
                    explicit = json.optBoolean("explicit", false),
                    musicVideoType = json.optString("musicVideoType").takeIf { it.isNotBlank() },
                )
            }
        }
    }

    private data class CachedPair(
        val song: CachedTrack,
        val video: CachedTrack,
        val updatedAtMs: Long,
    )

    private val ioMutex = Mutex()
    private val songIdToPair = ConcurrentHashMap<String, CachedPair>()
    private val videoIdToPair = ConcurrentHashMap<String, CachedPair>()

    @Volatile
    private var isLoaded = false

    private fun cacheFile(cacheDir: File): File = File(cacheDir, CACHE_FILE_NAME)

    suspend fun ensureLoaded(context: Context) {
        if (isLoaded) return
        val file = cacheFile(context.applicationContext.cacheDir)
        ioMutex.withLock {
            if (isLoaded) return
            withContext(Dispatchers.IO) {
                loadFromDiskLocked(file)
            }
            isLoaded = true
        }
    }

    fun getCachedCounterpart(
        currentId: String,
        targetMode: MediaFormatMode,
    ): MediaMetadata? {
        if (!isLoaded) return null
        return when (targetMode) {
            MediaFormatMode.VIDEO -> songIdToPair[currentId]?.video?.toMediaMetadata(MediaFormatMode.VIDEO)
            MediaFormatMode.SONG -> videoIdToPair[currentId]?.song?.toMediaMetadata(MediaFormatMode.SONG)
        }
    }

    suspend fun getCounterpart(
        context: Context,
        currentId: String,
        targetMode: MediaFormatMode,
    ): MediaMetadata? {
        ensureLoaded(context)
        return when (targetMode) {
            MediaFormatMode.VIDEO -> songIdToPair[currentId]?.video?.toMediaMetadata(MediaFormatMode.VIDEO)
            MediaFormatMode.SONG -> videoIdToPair[currentId]?.song?.toMediaMetadata(MediaFormatMode.SONG)
        }
    }

    suspend fun getKnownMode(context: Context, id: String): MediaFormatMode? {
        ensureLoaded(context)
        return getKnownModeSync(id)
    }

    fun getKnownModeSync(id: String): MediaFormatMode? {
        if (!isLoaded) return null
        return when {
            videoIdToPair.containsKey(id) -> MediaFormatMode.VIDEO
            songIdToPair.containsKey(id) -> MediaFormatMode.SONG
            else -> null
        }
    }

    suspend fun putPair(
        context: Context,
        song: MediaMetadata,
        video: MediaMetadata,
    ) {
        if (song.id.isBlank() || video.id.isBlank() || song.id == video.id) return
        ensureLoaded(context)
        val file = cacheFile(context.applicationContext.cacheDir)
        val pair = CachedPair(
            song = CachedTrack.fromMediaMetadata(song, MediaFormatMode.SONG),
            video = CachedTrack.fromMediaMetadata(video, MediaFormatMode.VIDEO),
            updatedAtMs = System.currentTimeMillis(),
        )
        ioMutex.withLock {
            // Remove any stale opposing links for either track ID
            songIdToPair.remove(song.id)?.let { old -> videoIdToPair.remove(old.video.id, old) }
            videoIdToPair.remove(video.id)?.let { old -> songIdToPair.remove(old.song.id, old) }
            songIdToPair[song.id] = pair
            videoIdToPair[video.id] = pair
            withContext(Dispatchers.IO) {
                persistLocked(file)
            }
        }
    }

    suspend fun getPairCount(context: Context): Int {
        ensureLoaded(context)
        return songIdToPair.size
    }

    fun getCacheSizeBytes(cacheDir: File): Long {
        val file = cacheFile(cacheDir)
        return if (file.exists()) file.length() else 0L
    }

    suspend fun clear(context: Context) {
        val file = cacheFile(context.applicationContext.cacheDir)
        ioMutex.withLock {
            songIdToPair.clear()
            videoIdToPair.clear()
            isLoaded = true
            withContext(Dispatchers.IO) {
                runCatching {
                    if (file.exists()) file.delete()
                }.onFailure { Timber.tag(TAG).w(it, "Failed to delete audio/video cache file") }
            }
        }
    }

    private fun loadFromDiskLocked(file: File) {
        if (!file.exists()) return
        runCatching {
            val raw = file.readText()
            if (raw.isBlank()) return
            val root = JSONObject(raw)
            val pairs = root.optJSONArray("pairs") ?: return
            for (i in 0 until pairs.length()) {
                val obj = pairs.optJSONObject(i) ?: continue
                val songObj = obj.optJSONObject("song") ?: continue
                val videoObj = obj.optJSONObject("video") ?: continue
                val song = CachedTrack.fromJson(songObj) ?: continue
                val video = CachedTrack.fromJson(videoObj) ?: continue
                val updatedAtMs = obj.optLong("updatedAtMs", 0L)
                val pair = CachedPair(song = song, video = video, updatedAtMs = updatedAtMs)
                songIdToPair[song.id] = pair
                videoIdToPair[video.id] = pair
            }
        }.onFailure { Timber.tag(TAG).w(it, "Failed to parse audio/video match cache; ignoring corrupt cache") }
    }

    private fun persistLocked(file: File) {
        runCatching {
            val pairsArray = JSONArray()
            songIdToPair.values.forEach { pair ->
                pairsArray.put(
                    JSONObject().apply {
                        put("song", pair.song.toJson())
                        put("video", pair.video.toJson())
                        put("updatedAtMs", pair.updatedAtMs)
                    }
                )
            }
            val root = JSONObject().apply {
                put("version", 1)
                put("pairs", pairsArray)
            }
            val tmp = File(file.parentFile, "$CACHE_FILE_NAME.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(file)) {
                file.writeText(root.toString())
                tmp.delete()
            }
        }.onFailure { Timber.tag(TAG).w(it, "Failed to persist audio/video match cache") }
    }
}
