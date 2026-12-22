/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.music.vivi.constants.ArtistSongSortType
import com.music.vivi.db.DatabaseDao
import com.music.vivi.db.entities.PlaylistEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.util.UUID

class WrappedManager(
    private val databaseDao: DatabaseDao,
    private val context: Context,
) {
    private val prepareMutex = Mutex()
    private val playlistMutex = Mutex()

    private val _state = MutableStateFlow(WrappedState())
    val state = _state.asStateFlow()

    suspend fun prepare(force: Boolean = false) {
        prepareMutex.withLock {
            if (!force && _state.value.loadState is WrappedLoadState.Ready) return
            if (force) {
                _state.update { it.copy(loadState = WrappedLoadState.Loading) }
            }

            val (fromTimestamp, toTimestamp) = WrappedConstants.yearRangeMs()
            try {
                val loaded = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val songsDeferred = async {
                            databaseDao.mostPlayedSongsStats(fromTimestamp, limit = 30, toTimeStamp = toTimestamp).first()
                        }
                        val artistsDeferred = async {
                            databaseDao.mostPlayedArtists(fromTimestamp, limit = 5, toTimeStamp = toTimestamp).first()
                        }
                        val albumsDeferred = async {
                            databaseDao.mostPlayedAlbums(fromTimestamp, limit = 5, toTimeStamp = toTimestamp).first()
                        }
                        val songCountDeferred = async {
                            databaseDao.getUniqueSongCountInRange(fromTimestamp, toTimestamp).first()
                        }
                        val artistCountDeferred = async {
                            databaseDao.getUniqueArtistCountInRange(fromTimestamp, toTimestamp).first()
                        }
                        val albumCountDeferred = async {
                            databaseDao.getUniqueAlbumCountInRange(fromTimestamp, toTimestamp).first()
                        }
                        val playTimeDeferred = async {
                            databaseDao.getTotalPlayTimeInRange(fromTimestamp, toTimestamp).first() ?: 0L
                        }
                        val existingPlaylistDeferred = async {
                            safeQuery("existingPlaylist", null) {
                                databaseDao.playlistsByCreateDateAsc().first()
                                    .firstOrNull { it.playlist.name == WrappedConstants.PLAYLIST_NAME }
                                    ?.id
                            }
                        }

                        val topSongs = songsDeferred.await().sortedByDescending { it.timeListened ?: 0L }
                        val topArtists = artistsDeferred.await().sortedByDescending { (it.timeListened ?: 0).toLong() }
                        val topAlbums = albumsDeferred.await().sortedByDescending { it.timeListened ?: 0L }
                        val totalPlayTimeMs = playTimeDeferred.await().coerceAtLeast(0L)
                        val existingPlaylistId = existingPlaylistDeferred.await()

                        val trackMap = buildTrackMap(
                            topSongs = topSongs,
                            topArtists = topArtists,
                            topAlbums = topAlbums,
                            fromTimestamp = fromTimestamp,
                            toTimestamp = toTimestamp,
                        )

                        val hasContent = totalPlayTimeMs > 0L ||
                            topSongs.isNotEmpty() ||
                            topArtists.isNotEmpty() ||
                            topAlbums.isNotEmpty()

                        WrappedState(
                            loadState = if (hasContent) WrappedLoadState.Ready else WrappedLoadState.Empty,
                            totalPlayTimeMs = totalPlayTimeMs,
                            totalMinutes = totalPlayTimeMs / 60_000L,
                            topSongs = topSongs,
                            topArtists = topArtists,
                            topAlbums = topAlbums,
                            uniqueSongCount = songCountDeferred.await(),
                            uniqueArtistCount = artistCountDeferred.await(),
                            uniqueAlbumCount = albumCountDeferred.await(),
                            trackMap = trackMap,
                            playlistCreationState = existingPlaylistId
                                ?.let { PlaylistCreationState.Success(it) }
                                ?: PlaylistCreationState.Idle,
                        )
                    }
                }
                _state.value = loaded
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag("WrappedManager").e(e, "Failed to prepare Wrapped data")
                _state.update { it.copy(loadState = WrappedLoadState.Error(e.message)) }
            }
        }
    }

    suspend fun createPlaylist(imageResName: String): PlaylistCreationState = playlistMutex.withLock {
        val current = _state.value.playlistCreationState
        if (current is PlaylistCreationState.Success || current is PlaylistCreationState.Creating) {
            return current
        }

        _state.update { it.copy(playlistCreationState = PlaylistCreationState.Creating) }
        val result = try {
            withContext(Dispatchers.IO) {
                val existingId = databaseDao.playlistsByCreateDateAsc().first()
                    .firstOrNull { it.playlist.name == WrappedConstants.PLAYLIST_NAME }
                    ?.id
                if (existingId != null) {
                    return@withContext PlaylistCreationState.Success(existingId)
                }

                val (fromTimestamp, toTimestamp) = WrappedConstants.yearRangeMs()
                val songIds = databaseDao
                    .mostPlayedSongsStats(fromTimestamp, limit = -1, toTimeStamp = toTimestamp)
                    .first()
                    .map { it.id }

                val playlistId = UUID.randomUUID().toString()
                val coverFile = savePlaylistCover(playlistId, imageResName)

                try {
                    val entity = PlaylistEntity(
                        id = playlistId,
                        name = WrappedConstants.PLAYLIST_NAME,
                        thumbnailUrl = coverFile?.toURI()?.toString(),
                        bookmarkedAt = LocalDateTime.now(),
                        isEditable = true,
                    )
                    databaseDao.insert(entity)

                    val created = databaseDao.playlist(playlistId).first()
                        ?: throw IllegalStateException("Created playlist not found")
                    if (songIds.isNotEmpty()) {
                        databaseDao.addSongToPlaylist(created, songIds)
                    }
                    PlaylistCreationState.Success(playlistId)
                } catch (e: Exception) {
                    coverFile?.delete()
                    throw e
                }
            }
        } catch (e: CancellationException) {
            _state.update { it.copy(playlistCreationState = PlaylistCreationState.Idle) }
            throw e
        } catch (e: Exception) {
            Timber.tag("WrappedManager").e(e, "Failed to save Wrapped playlist")
            PlaylistCreationState.Error(e.message)
        }

        _state.update { it.copy(playlistCreationState = result) }
        result
    }

    private fun savePlaylistCover(playlistId: String, imageResName: String): File? {
        val drawableId = context.resources.getIdentifier(imageResName, "drawable", context.packageName)
        if (drawableId == 0) return null
        val bitmap = BitmapFactory.decodeResource(context.resources, drawableId) ?: return null
        val dir = File(context.filesDir, "wrapped").apply { mkdirs() }
        val file = File(dir, "$playlistId.png")
        return try {
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
            file
        } catch (e: Exception) {
            file.delete()
            Timber.tag("WrappedManager").w(e, "Could not persist Wrapped playlist cover")
            null
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun buildTrackMap(
        topSongs: List<com.music.vivi.db.entities.SongWithStats>,
        topArtists: List<com.music.vivi.db.entities.Artist>,
        topAlbums: List<com.music.vivi.db.entities.Album>,
        fromTimestamp: Long,
        toTimestamp: Long,
    ): Map<WrappedPage, String> {
        val leadSong = topSongs.firstOrNull()?.id ?: return emptyMap()
        val introSong = topSongs.drop(5).randomOrNull()?.id ?: topSongs.last().id
        val artistSong = topArtists.firstOrNull()?.let { artist ->
            safeQuery("artistTrack", null) {
                val songs = databaseDao.artistSongs(
                    artistId = artist.id,
                    sortType = ArtistSongSortType.PLAY_TIME,
                    descending = true,
                    fromTimeStamp = fromTimestamp,
                    toTimeStamp = toTimestamp,
                ).first()
                songs.firstOrNull { it.id != leadSong }?.id ?: songs.firstOrNull()?.id
            }
        } ?: leadSong

        val albumSong = topAlbums.firstOrNull()?.let { album ->
            safeQuery("albumTrack", null) {
                databaseDao.albumSongs(album.id).first().randomOrNull()?.id
            }
        } ?: leadSong

        val recapSong = topSongs.drop(1).take(4).randomOrNull()?.id ?: leadSong

        return mapOf(
            WrappedPage.Intro to introSong,
            WrappedPage.Time to introSong,
            WrappedPage.TopSong to leadSong,
            WrappedPage.TopSongs to leadSong,
            WrappedPage.TopArtist to artistSong,
            WrappedPage.TopArtists to artistSong,
            WrappedPage.TopAlbums to albumSong,
            WrappedPage.Playlist to recapSong,
            WrappedPage.Recap to recapSong,
        )
    }

    private suspend inline fun <T> safeQuery(
        label: String,
        default: T,
        crossinline block: suspend () -> T,
    ): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.tag("WrappedManager").e(e, "Wrapped query failed: $label")
        default
    }
}
