/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.lyricsprovider.model

/**
 * One lyrics result plus metadata of the recording it came from,
 * when the provider knows it. Mirrors the app-side LyricsCandidate.
 */
data class ProviderCandidate(
    val lyrics: String,
    val sourceTitle: String? = null,
    val sourceArtist: String? = null,
    val sourceDurationSec: Int = 0,
    val sourceAlbum: String? = null,
    val videoIdKeyed: Boolean = false,
)
