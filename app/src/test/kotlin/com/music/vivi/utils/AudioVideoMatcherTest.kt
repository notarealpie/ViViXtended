/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.utils

import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_ATV
import com.music.vivi.models.MediaMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioVideoMatcherTest {
    @Test
    fun pickBestMatchRejectsUnrelatedCandidateWhenMinScoreSet() {
        val video = MediaMetadata(
            id = "vid1",
            title = "Completely Different Vlog",
            artists = listOf(MediaMetadata.Artist("a1", "Random Creator")),
            duration = 620,
            musicVideoType = "MUSIC_VIDEO_TYPE_UGC",
        )
        val unrelatedSong = MediaMetadata(
            id = "song1",
            title = "Midnight Rain",
            artists = listOf(MediaMetadata.Artist("a2", "Taylor Swift")),
            duration = 175,
            musicVideoType = MUSIC_VIDEO_TYPE_ATV,
        )

        val result = AudioVideoMatcher.pickBestMatch(
            source = video,
            candidates = listOf(unrelatedSong),
            targetMode = MediaFormatMode.SONG,
            minScore = 50.0,
        )

        assertNull(result)
    }

    @Test
    fun pickBestMatchSelectsMatchingStudioSongAboveMinScore() {
        val video = MediaMetadata(
            id = "vid2",
            title = "Blinding Lights (Official Music Video)",
            artists = listOf(MediaMetadata.Artist("a1", "The Weeknd")),
            duration = 202,
            musicVideoType = "MUSIC_VIDEO_TYPE_OMV",
        )
        val liveCover = MediaMetadata(
            id = "songLive",
            title = "Blinding Lights (Live Acoustic Cover)",
            artists = listOf(MediaMetadata.Artist("a2", "Someone Else")),
            duration = 210,
            musicVideoType = MUSIC_VIDEO_TYPE_ATV,
        )
        val studioSong = MediaMetadata(
            id = "songStudio",
            title = "Blinding Lights",
            artists = listOf(MediaMetadata.Artist("a1", "The Weeknd")),
            duration = 200,
            album = MediaMetadata.Album("alb1", "After Hours"),
            musicVideoType = MUSIC_VIDEO_TYPE_ATV,
        )

        val result = AudioVideoMatcher.pickBestMatch(
            source = video,
            candidates = listOf(liveCover, studioSong),
            targetMode = MediaFormatMode.SONG,
            minScore = 50.0,
        )

        assertEquals("songStudio", result?.id)
    }
}
