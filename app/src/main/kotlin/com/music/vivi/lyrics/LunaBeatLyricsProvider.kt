/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.lyrics

import android.content.Context
import com.music.lunabeat.LunaBeat
import com.music.vivi.constants.EnableLunaBeatKey
import com.music.vivi.utils.dataStore
import com.music.vivi.utils.get

object LunaBeatLyricsProvider : LyricsProvider {
    override val name = "LunaBeat"

    override fun isEnabled(context: Context): Boolean =
        context.dataStore[EnableLunaBeatKey] ?: true

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
    ): Result<String> = LunaBeat.getLyrics(title, artist, duration, album)

    override suspend fun getCandidates(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
    ): List<LyricsCandidate> =
        LunaBeat.getCandidates(title, artist, duration, album).map { c ->
            LyricsCandidate(
                providerName = name,
                lyrics = c.lyrics,
                sourceTitle = c.sourceTitle,
                sourceArtist = c.sourceArtist,
                sourceDurationSec = c.sourceDurationSec,
                sourceAlbum = c.sourceAlbum,
                videoIdKeyed = c.videoIdKeyed,
            )
        }
}
