/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.lyrics

/**
 * Shared candidate scoring for lyrics selection.
 *
 * Hybrid ranking (owner decision): candidates without credible match
 * evidence are discarded first; among credible candidates, word-synced
 * beats line-synced beats plain, then match score, then provider order.
 * Candidates without source metadata score as neutral ([NEUTRAL]) and
 * are always credible — most existing providers only return lyrics text.
 */
object LyricsRanking {
    const val NEUTRAL = 6
    const val SOFT_MIN = 2

    data class ScoredCandidate(
        val candidate: LyricsCandidate,
        val syncRank: Int,
        val matchScore: Int?,
    ) {
        val credible: Boolean
            get() = matchScore == null || matchScore >= SOFT_MIN || candidate.videoIdKeyed
    }

    fun syncRankOf(type: LyricsUtils.SyncType): Int = when (type) {
        LyricsUtils.SyncType.WORD -> 2
        LyricsUtils.SyncType.LINE -> 1
        LyricsUtils.SyncType.NONE -> 0
    }

    fun pick(candidates: List<ScoredCandidate>, prioritizeSync: Boolean): ScoredCandidate? {
        val credible = candidates.filter { it.credible }
        val pool = credible.ifEmpty { candidates }
        if (pool.isEmpty()) return null
        return if (prioritizeSync) {
            pool.sortedWith(
                compareByDescending<ScoredCandidate> { it.syncRank }
                    .thenByDescending { it.matchScore ?: NEUTRAL }
                    .thenBy { it.candidate.providerIndex }
            ).firstOrNull()
        } else {
            pool.sortedWith(
                compareBy<ScoredCandidate> { it.candidate.providerIndex }
                    .thenByDescending { it.matchScore ?: NEUTRAL }
                    .thenByDescending { it.syncRank }
            ).firstOrNull()
        }
    }

    /**
     * Evidence score (max 8) for a candidate's source metadata against the query,
     * or null when the candidate carries no metadata to score.
     */
    fun matchScore(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
        candidate: LyricsCandidate,
    ): Int? {
        if (candidate.sourceTitle.isNullOrBlank() &&
            candidate.sourceArtist.isNullOrBlank() &&
            candidate.sourceDurationSec <= 0 &&
            candidate.sourceAlbum.isNullOrBlank()
        ) {
            return null
        }
        return titleScore(title, candidate.sourceTitle) +
            artistScore(artist, candidate.sourceArtist) +
            durationScore(durationSec, candidate.sourceDurationSec) +
            albumScore(album, candidate.sourceAlbum)
    }

    private fun normalize(text: String?): String =
        text.orEmpty()
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N} ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun titleScore(query: String, source: String?): Int {
        val q = normalize(query)
        val s = normalize(source)
        if (q.isEmpty() || s.isEmpty()) return 0
        if (q == s || q.contains(s) || s.contains(q)) return 2
        val qTokens = q.split(" ").toSet()
        val sTokens = s.split(" ").toSet()
        if (qTokens.isEmpty() || sTokens.isEmpty()) return 0
        val jaccard = qTokens.intersect(sTokens).size.toFloat() /
            qTokens.union(sTokens).size.toFloat()
        return if (jaccard >= 0.35f) 1 else 0
    }

    private fun artistTokens(artist: String?): Set<String> =
        normalize(artist)
            .split(Regex("\\bfeat\\.?\\b|\\bft\\.?\\b|\\bwith\\b|,|&|/"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    private fun artistScore(query: String, source: String?): Int {
        val q = normalize(query)
        val s = normalize(source)
        if (q.isEmpty() || s.isEmpty()) return 0
        if (q == s || q.contains(s) || s.contains(q)) return 3
        val qTokens = artistTokens(query)
        val sTokens = artistTokens(source)
        return if (qTokens.intersect(sTokens).isNotEmpty()) 1 else 0
    }

    private fun durationScore(querySec: Int, sourceSec: Int): Int {
        if (querySec <= 0 || sourceSec <= 0) return 0
        val delta = kotlin.math.abs(querySec - sourceSec)
        return when {
            delta <= 2 -> 2
            delta <= 5 -> 1
            else -> 0
        }
    }

    private fun albumScore(query: String?, source: String?): Int {
        val q = normalize(query)
        val s = normalize(source)
        if (q.isEmpty() || s.isEmpty()) return 0
        return if (q == s || q.contains(s) || s.contains(q)) 1 else 0
    }
}
