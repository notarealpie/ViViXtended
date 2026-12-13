/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.vivi.utils

import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_ATV
import com.music.vivi.models.MediaMetadata
import com.music.vivi.models.toMediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.Locale
import kotlin.math.abs

/**
 * Searches YouTube Music for matching studio songs or music videos and scores candidates
 * for accurate automated Song <-> Video format switching.
 */
object AudioVideoMatcher {
    private const val TAG = "AudioVideoMatcher"
    private const val DEFAULT_VIDEO_TYPE = "MUSIC_VIDEO_TYPE_OMV"

    private val bracketNoiseRegex = Regex(
        """[\(\[\{][^)\]\}]*(official|music\s*video|lyric|lyrics|audio|visualizer|mv|m/v|hd|4k|uhd|hq|remaster(?:ed)?|explicit|clean|video)[^)\]\}]*[\)\]\}]""",
        RegexOption.IGNORE_CASE,
    )
    private val trailingNoiseRegex = Regex(
        """\s*[-|•]\s*(official\s*(music\s*)?video|official\s*audio|lyric\s*video|visualizer|m/?v|4k|hd)\s*$""",
        RegexOption.IGNORE_CASE,
    )
    private val nonAlnumRegex = Regex("""[^\p{L}\p{N}\s]""")
    private val whitespaceRegex = Regex("""\s+""")

    private val videoPenaltyKeywords = listOf(
        "lyric", "lyrics", "karaoke", "instrumental", "cover", "sped up", "slowed",
        "nightcore", "8d audio", "bass boosted", "reaction", "shorts", "teaser", "trailer",
        "behind the scenes", "making of", "tutorial", "piano", "guitar cover", "remix",
    )

    private val songPenaltyKeywords = listOf(
        "karaoke", "instrumental", "cover", "sped up", "slowed", "nightcore",
        "8d audio", "bass boosted", "remix", "live", "acoustic", "mashup",
    )

    fun buildDefaultQuery(
        source: MediaMetadata,
        targetMode: MediaFormatMode,
    ): String {
        val cleanTitle = cleanTitleForSearch(source.title)
        val artists = source.artists
            .map { cleanArtistName(it.name) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(2)
            .joinToString(" ")
        val base = listOf(cleanTitle, artists).filter { it.isNotBlank() }.joinToString(" ").trim()
        return when (targetMode) {
            MediaFormatMode.VIDEO -> "$base official video".trim()
            MediaFormatMode.SONG -> base
        }
    }

    suspend fun searchCandidates(
        source: MediaMetadata,
        targetMode: MediaFormatMode,
        customQuery: String? = null,
    ): List<MediaMetadata> = withContext(Dispatchers.IO) {
        val filter = when (targetMode) {
            MediaFormatMode.VIDEO -> YouTube.SearchFilter.FILTER_VIDEO
            MediaFormatMode.SONG -> YouTube.SearchFilter.FILTER_SONG
        }
        val query = customQuery?.trim()?.takeIf { it.isNotEmpty() }
            ?: buildDefaultQuery(source, targetMode)

        val primary = executeSearch(query, filter, source.id, targetMode)
        if (primary.isNotEmpty() || customQuery != null) {
            return@withContext primary
        }

        // Fallback query without "official video" suffix if the strict query returned nothing
        val fallbackQuery = listOf(
            cleanTitleForSearch(source.title),
            source.artists.firstOrNull()?.name?.let(::cleanArtistName).orEmpty(),
        ).filter { it.isNotBlank() }.joinToString(" ").trim()

        if (fallbackQuery.isNotBlank() && !fallbackQuery.equals(query, ignoreCase = true)) {
            executeSearch(fallbackQuery, filter, source.id, targetMode)
        } else {
            emptyList()
        }
    }

    private suspend fun executeSearch(
        query: String,
        filter: YouTube.SearchFilter,
        excludeId: String,
        targetMode: MediaFormatMode,
    ): List<MediaMetadata> {
        val page = YouTube.search(query, filter).getOrElse { error ->
            Timber.tag(TAG).w(error, "YouTube.search failed for query='$query'")
            return emptyList()
        }
        return page.items
            .filterIsInstance<SongItem>()
            .filter { it.id.isNotBlank() && it.id != excludeId }
            .distinctBy { it.id }
            .take(20)
            .map { item ->
                val baseMeta = item.toMediaMetadata()
                when (targetMode) {
                    MediaFormatMode.VIDEO -> baseMeta.copy(
                        musicVideoType = baseMeta.musicVideoType?.takeIf { it != MUSIC_VIDEO_TYPE_ATV }
                            ?: DEFAULT_VIDEO_TYPE
                    )
                    MediaFormatMode.SONG -> baseMeta.copy(
                        musicVideoType = MUSIC_VIDEO_TYPE_ATV
                    )
                }
            }
    }

    fun pickBestMatch(
        source: MediaMetadata,
        candidates: List<MediaMetadata>,
        targetMode: MediaFormatMode,
        minScore: Double = Double.NEGATIVE_INFINITY,
    ): MediaMetadata? {
        if (candidates.isEmpty()) return null
        val scored = candidates.mapIndexed { index, candidate ->
            candidate to scoreCandidate(source, candidate, targetMode, index)
        }
        return scored.maxByOrNull { it.second }?.takeIf { it.second >= minScore }?.first
    }

    private fun scoreCandidate(
        source: MediaMetadata,
        candidate: MediaMetadata,
        targetMode: MediaFormatMode,
        rankIndex: Int,
    ): Double {
        var score = 0.0

        val sourceTitleNorm = normalize(cleanTitleForSearch(source.title))
        val candTitleRawNorm = normalize(candidate.title)
        val candTitleCleanNorm = normalize(cleanTitleForSearch(candidate.title))
        val sourceRawLower = source.title.lowercase(Locale.ROOT)
        val candRawLower = candidate.title.lowercase(Locale.ROOT)

        // 1. Title similarity
        val titleJaccard = tokenJaccard(sourceTitleNorm, candTitleCleanNorm)
        score += titleJaccard * 55.0
        if (sourceTitleNorm.isNotBlank() && candTitleCleanNorm == sourceTitleNorm) {
            score += 24.0
        } else if (sourceTitleNorm.isNotBlank() &&
            (candTitleRawNorm.contains(sourceTitleNorm) || sourceTitleNorm.contains(candTitleCleanNorm))
        ) {
            score += 14.0
        }

        // 2. Artist / channel match
        val sourceArtists = source.artists.map { normalize(cleanArtistName(it.name)) }.filter { it.isNotBlank() }
        val candArtists = candidate.artists.map { normalize(cleanArtistName(it.name)) }.filter { it.isNotBlank() }
        val candCombined = (candArtists + candTitleRawNorm).joinToString(" ")
        if (sourceArtists.isNotEmpty()) {
            val matchedArtists = sourceArtists.count { srcArtist ->
                candArtists.any { it == srcArtist || it.contains(srcArtist) || srcArtist.contains(it) } ||
                    candCombined.contains(srcArtist)
            }
            score += (matchedArtists.toDouble() / sourceArtists.size) * 35.0
            if (matchedArtists == 0) {
                score -= 22.0
            }
        }

        // 3. Duration proximity
        if (source.duration > 0 && candidate.duration > 0) {
            val diff = abs(candidate.duration - source.duration)
            score += when {
                diff <= 5 -> 20.0
                diff <= 15 -> 14.0
                diff <= 35 -> 6.0
                diff <= 75 -> -4.0
                else -> -20.0
            }
            // Strongly penalize YouTube Shorts / teasers for full songs
            if (source.duration >= 60 && candidate.duration < 45) {
                score -= 35.0
            }
        }

        // 4. Target-format specific cues
        when (targetMode) {
            MediaFormatMode.VIDEO -> {
                if (candRawLower.contains("official music video")) score += 22.0
                else if (candRawLower.contains("official video") || candRawLower.contains("music video")) score += 16.0
                else if (candRawLower.contains("m/v") || candRawLower.contains("mv")) score += 10.0

                if (candidate.musicVideoType?.contains("OMV", ignoreCase = true) == true) {
                    score += 12.0
                }
                if (candRawLower.contains("official audio")) {
                    score -= 18.0
                }
                for (kw in videoPenaltyKeywords) {
                    if (candRawLower.contains(kw) && !sourceRawLower.contains(kw)) {
                        score -= 16.0
                    }
                }
            }

            MediaFormatMode.SONG -> {
                if (candidate.musicVideoType == MUSIC_VIDEO_TYPE_ATV) score += 16.0
                if (candidate.album != null) score += 10.0
                for (kw in songPenaltyKeywords) {
                    if (candRawLower.contains(kw) && !sourceRawLower.contains(kw)) {
                        score -= 16.0
                    }
                }
            }
        }

        // 5. Mild preference for higher YouTube Music search ranking as a tie-breaker
        score += (10 - rankIndex.coerceAtMost(10)) * 0.8

        return score
    }

    private fun cleanTitleForSearch(title: String): String =
        title
            .replace(bracketNoiseRegex, " ")
            .replace(trailingNoiseRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()
            .ifBlank { title.trim() }

    private fun cleanArtistName(name: String): String =
        name
            .replace(" - Topic", "", ignoreCase = true)
            .replace("VEVO", "", ignoreCase = true)
            .replace("Official", "", ignoreCase = true)
            .replace(whitespaceRegex, " ")
            .trim()

    private fun normalize(text: String): String =
        text.lowercase(Locale.ROOT)
            .replace(nonAlnumRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()

    private fun tokenJaccard(a: String, b: String): Double {
        if (a.isBlank() || b.isBlank()) return 0.0
        val setA = a.split(' ').filter { it.isNotBlank() }.toSet()
        val setB = b.split(' ').filter { it.isNotBlank() }.toSet()
        if (setA.isEmpty() || setB.isEmpty()) return 0.0
        val intersection = setA.intersect(setB).size.toDouble()
        val union = setA.union(setB).size.toDouble()
        return if (union > 0.0) intersection / union else 0.0
    }
}
