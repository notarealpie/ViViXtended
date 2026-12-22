/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped

import androidx.compose.runtime.Immutable
import com.music.vivi.db.entities.Album
import com.music.vivi.db.entities.Artist
import com.music.vivi.db.entities.SongWithStats

enum class WrappedPage {
    Intro,
    Time,
    TopSong,
    TopSongs,
    TopArtist,
    TopArtists,
    TopAlbums,
    Playlist,
    Recap;

    val autoAdvances: Boolean
        get() = this != Intro && this != Playlist && this != Recap
}

sealed interface WrappedLoadState {
    data object Loading : WrappedLoadState
    data object Ready : WrappedLoadState
    data object Empty : WrappedLoadState
    data class Error(val message: String?) : WrappedLoadState
}

sealed interface PlaylistCreationState {
    data object Idle : PlaylistCreationState
    data object Creating : PlaylistCreationState
    data class Success(val playlistId: String) : PlaylistCreationState
    data class Error(val message: String?) : PlaylistCreationState
}

@Immutable
data class WrappedState(
    val loadState: WrappedLoadState = WrappedLoadState.Loading,
    val totalPlayTimeMs: Long = 0L,
    val totalMinutes: Long = 0L,
    val topSongs: List<SongWithStats> = emptyList(),
    val topArtists: List<Artist> = emptyList(),
    val topAlbums: List<Album> = emptyList(),
    val uniqueSongCount: Int = 0,
    val uniqueArtistCount: Int = 0,
    val uniqueAlbumCount: Int = 0,
    val trackMap: Map<WrappedPage, String> = emptyMap(),
    val playlistCreationState: PlaylistCreationState = PlaylistCreationState.Idle,
) {
    val topSong: SongWithStats? get() = topSongs.firstOrNull()
    val topArtist: Artist? get() = topArtists.firstOrNull()
    val topAlbum: Album? get() = topAlbums.firstOrNull()
    val isDataReady: Boolean get() = loadState !is WrappedLoadState.Loading
    val hasContent: Boolean
        get() = totalPlayTimeMs > 0L || topSongs.isNotEmpty() || topArtists.isNotEmpty() || topAlbums.isNotEmpty()
}
