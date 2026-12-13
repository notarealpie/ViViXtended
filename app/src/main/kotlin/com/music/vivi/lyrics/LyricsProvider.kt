/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.lyrics

import android.content.Context

interface LyricsProvider {
    val name: String

    fun isEnabled(context: Context): Boolean

    suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String? = null,
    ): Result<String>

    suspend fun getAllLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String? = null,
        callback: (String) -> Unit,
    ) {
        getLyrics(id, title, artist, duration, album).onSuccess(callback)
    }

    /**
     * Scored-candidate form of [getLyrics] used by LyricsHelper's hybrid
     * ranking. Providers that know their source track's metadata should
     * override this; the default wraps [getLyrics] with no metadata.
     */
    suspend fun getCandidates(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String? = null,
    ): List<LyricsCandidate> =
        getLyrics(id, title, artist, duration, album).fold(
            { lyrics -> listOf(LyricsCandidate(providerName = name, lyrics = lyrics)) },
            { emptyList() },
        )
}

/**
 * One lyrics result plus the metadata of the recording it came from,
 * when the provider knows it. [providerIndex] is assigned by
 * LyricsHelper from the user's provider order (-1 = unassigned).
 */
data class LyricsCandidate(
    val providerName: String,
    val lyrics: String,
    val providerIndex: Int = -1,
    val sourceTitle: String? = null,
    val sourceArtist: String? = null,
    val sourceDurationSec: Int = 0,
    val sourceAlbum: String? = null,
    val videoIdKeyed: Boolean = false,
)
