package com.music.vivi.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsRankingTest {

    private fun candidate(
        lyrics: String,
        index: Int,
        title: String? = null,
        artist: String? = null,
        durationSec: Int = 0,
        album: String? = null,
    ) = LyricsCandidate(
        providerName = "P$index",
        lyrics = lyrics,
        providerIndex = index,
        sourceTitle = title,
        sourceArtist = artist,
        sourceDurationSec = durationSec,
        sourceAlbum = album,
    )

    private fun scored(c: LyricsCandidate, syncRank: Int, matchScore: Int?) =
        LyricsRanking.ScoredCandidate(c, syncRank, matchScore)

    @Test
    fun hybridPrefersWordOverHigherPriorityLine() {
        val line = scored(candidate("line", 0), syncRank = 1, matchScore = 8)
        val word = scored(candidate("word", 3), syncRank = 2, matchScore = 6)
        assertEquals("word", LyricsRanking.pick(listOf(line, word), prioritizeSync = true)?.candidate?.lyrics)
    }

    @Test
    fun hybridDiscardsBadMatchWordInFavorOfCredibleLine() {
        // Word-synced but for a completely different recording: match evidence is 0.
        val badWord = scored(
            candidate("wrong-word", 0, title = "Other Song", artist = "Someone Else", durationSec = 999),
            syncRank = 2,
            matchScore = LyricsRanking.matchScore(
                title = "Real Song",
                artist = "Real Artist",
                durationSec = 200,
                album = null,
                candidate = candidate("x", 0, title = "Other Song", artist = "Someone Else", durationSec = 999),
            ),
        )
        assertEquals(0, badWord.matchScore)
        val line = scored(candidate("line", 1), syncRank = 1, matchScore = null)
        assertEquals("line", LyricsRanking.pick(listOf(badWord, line), prioritizeSync = true)?.candidate?.lyrics)
    }

    @Test
    fun providerOrderWinsWhenNotPrioritizingSync() {
        val plainFirst = scored(candidate("plain", 0), syncRank = 0, matchScore = 5)
        val wordSecond = scored(candidate("word", 1), syncRank = 2, matchScore = 8)
        assertEquals(
            "plain",
            LyricsRanking.pick(listOf(wordSecond, plainFirst), prioritizeSync = false)?.candidate?.lyrics,
        )
    }

    @Test
    fun matchScoreExactMetadataIsMaxAndAbsentMetadataIsNeutral() {
        val exact = candidate("x", 0, title = "Real Song", artist = "Real Artist", durationSec = 201, album = "Album")
        assertEquals(
            8,
            LyricsRanking.matchScore("Real Song", "Real Artist", 200, "Album", exact),
        )
        assertNull(LyricsRanking.matchScore("Real Song", "Real Artist", 200, "Album", candidate("x", 0)))
        assertTrue(scored(candidate("x", 0), 0, null).credible)
    }

    @Test
    fun deserializeProviderOrderAppendsMissingDefaults() {
        val restored = LyricsProviderRegistry.deserializeProviderOrder("LrcLib,Kugou,LrcLib")
        assertEquals(listOf("LrcLib", "Kugou"), restored.take(2))
        assertTrue("AMLL" in restored)
        assertTrue("QQ" in restored)
        assertEquals(LyricsProviderRegistry.getDefaultProviderOrder().size, restored.size)
    }
}
