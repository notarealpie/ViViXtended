/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.ui.screens.wrapped

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class WrappedViewModel @Inject constructor(
    private val wrappedManager: WrappedManager,
) : ViewModel() {

    val state: StateFlow<WrappedState> = wrappedManager.state

    init {
        viewModelScope.launch {
            wrappedManager.prepare()
        }
    }

    fun retry() {
        viewModelScope.launch {
            wrappedManager.prepare(force = true)
        }
    }

    fun createPlaylist(imageResName: String, onResult: (PlaylistCreationState) -> Unit = {}) {
        viewModelScope.launch {
            val result = wrappedManager.createPlaylist(imageResName)
            onResult(result)
        }
    }
}

fun WrappedState.buildPages(): List<WrappedPage> = buildList {
    add(WrappedPage.Intro)
    add(WrappedPage.Time)
    if (topSong != null) add(WrappedPage.TopSong)
    if (topSongs.size >= 2) add(WrappedPage.TopSongs)
    if (topArtist != null) add(WrappedPage.TopArtist)
    if (topArtists.size >= 2) add(WrappedPage.TopArtists)
    if (topAlbums.isNotEmpty()) add(WrappedPage.TopAlbums)
    if (topSongs.isNotEmpty()) add(WrappedPage.Playlist)
    add(WrappedPage.Recap)
}
