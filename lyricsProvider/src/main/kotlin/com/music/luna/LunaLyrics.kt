/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.luna

import com.music.lyricsprovider.EngineSupport
import com.music.lyricsprovider.model.ProviderCandidate
import org.json.JSONObject
import kotlin.random.Random

/**
 * Luna (Qishui/Douyin) lyrics. Search via the Luna Android API, then fetch
 * lyrics from the web SEO track endpoint. KRC/YRC word timings are
 * converted to rich-sync LRC; plain LRC passes through unchanged.
 */
object LunaLyrics {

    private const val SEARCH_URL = "https://api.qishui.com/luna/search/track"
    private const val DETAIL_URL = "https://beta-luna.douyin.com/luna/h5/seo_track"

    private const val SEARCH_UA =
        "com.luna.music/100198030 (Linux; U; Android 15; zh_CN_#Hans; ABR-AL80; Build/V417IR;tt-ok/3.12.13.19)"
    private const val WEB_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private val client by lazy { EngineSupport.httpClient() }
    private val throttle = EngineSupport.Throttle(250L)

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): Result<String> = runCatching {
        getCandidates(title, artist, durationSec, album).firstOrNull()?.lyrics
            ?: throw IllegalStateException("No Luna lyrics")
    }

    suspend fun getCandidates(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<ProviderCandidate> {
        if (title.isBlank() || artist.isBlank()) return emptyList()
        val tracks = searchTracks(title, artist, durationSec, album)
        val results = mutableListOf<ProviderCandidate>()
        for (track in tracks) {
            if (results.size >= 5) break
            val lyrics = fetchLyricsByTrackId(track.id) ?: continue
            results.add(
                ProviderCandidate(
                    lyrics = lyrics,
                    sourceTitle = track.title,
                    sourceArtist = track.artist,
                    sourceDurationSec = track.durationSec,
                    sourceAlbum = album,
                )
            )
        }
        return results
    }

    private data class TrackHit(
        val id: String,
        val title: String,
        val artist: String,
        val durationSec: Int,
        val isOriginal: Boolean,
        val score: Int,
    )

    private fun generateClientId(): String =
        Random.nextLong(10_000_000, 99_999_999).toString() +
            Random.nextLong(10_000_000, 99_999_999).toString()

    private suspend fun searchTracks(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<TrackHit> {
        throttle.await()
        val keyword = EngineSupport.encode("$artist $title")
        val installId = generateClientId()
        val deviceId = generateClientId()
        val url = SEARCH_URL +
            "?device_platform=android&os=android&ssmix=a" +
            "&cdid=46556f98-1720-4248-83da-62b74b60b46a" +
            "&channel=xiaomi_8478_64&aid=386088&app_name=luna" +
            "&version_code=100198030&version_name=19.8.0" +
            "&manifest_version_code=100198030&update_version_code=100198030" +
            "&resolution=1080*1920&dpi=480&device_type=ABR-AL80&device_brand=HUAWEI" +
            "&language=zh&os_api=35&os_version=15&ac=wifi&device_model=ABR-AL80" +
            "&tz_name=Asia/Shanghai&tz_offset=28800&package=com.luna.music" +
            "&sim_region=cn&iid=$installId&device_id=$deviceId" +
            "&_rticket=${System.currentTimeMillis()}&q=$keyword&cursor=0&count=20"
        val text = EngineSupport.getText(
            client, url,
            mapOf("User-Agent" to SEARCH_UA, "Accept" to "*/*"),
        ) ?: return emptyList()
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
        val groups = root.optJSONArray("result_groups") ?: return emptyList()

        val hits = mutableListOf<TrackHit>()
        for (g in 0 until groups.length()) {
            val data = groups.optJSONObject(g)?.optJSONArray("data") ?: continue
            for (i in 0 until data.length()) {
                val item = data.optJSONObject(i) ?: continue
                val meta = item.optJSONObject("meta") ?: continue
                if (meta.optString("item_type", "") != "track") continue
                val trackObj = item.optJSONObject("entity")?.optJSONObject("track") ?: continue
                val id = trackObj.optString("id", "")
                if (id.isEmpty()) continue
                val hitTitle = trackObj.optString("name", "")
                val hitArtist = trackObj.optJSONArray("artists")
                    ?.optJSONObject(0)?.optString("name", "").orEmpty()
                val hitDuration = (trackObj.optLong("duration", 0L) / 1000L).toInt()
                val isOriginal = trackObj.optJSONObject("label_info")
                    ?.optBoolean("is_original", false) ?: false
                val score = EngineSupport.evidenceScore(
                    title, artist, durationSec, album,
                    hitTitle, hitArtist, hitDuration, null,
                )
                hits.add(TrackHit(id, hitTitle, hitArtist, hitDuration, isOriginal, score))
            }
        }
        val sortedHits = hits.sortedByDescending { it.score + if (it.isOriginal) 10 else 0 }
        val gated = sortedHits.filter { it.score >= 2 }
        return if (gated.isNotEmpty()) gated else sortedHits.take(1)
    }

    private suspend fun fetchLyricsByTrackId(trackId: String): String? {
        throttle.await()
        val url = "$DETAIL_URL?track_id=${EngineSupport.encode(trackId)}&device_platform=web"
        val text = EngineSupport.getText(
            client, url,
            mapOf("User-Agent" to WEB_UA, "Accept" to "*/*"),
        ) ?: return null
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val lyricInfo = root.optJSONObject("lyric") ?: return null
        val content = lyricInfo.optString("content", "")
        if (content.isBlank()) return null
        val type = lyricInfo.optString("type", "lrc")
        return if (type == "krc") {
            convertKrc(content)?.takeIf { it.isNotBlank() } ?: content
        } else {
            content
        }
    }

    /**
     * Converts KRC/YRC (`[start,duration]<offset,duration,flag>word...`)
     * to rich-sync LRC (`[mm:ss.xx]<mm:ss.xx>word...`).
     */
    private fun convertKrc(krc: String): String? {
        val lineRegex = Regex("^\\[(\\d+),(\\d+)](.*)$")
        val wordRegex = Regex("<(\\d+),(\\d+),\\d+>([^<]*)")
        val out = mutableListOf<String>()
        for (rawLine in krc.split(Regex("\\r?\\n"))) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val lineMatch = lineRegex.matchEntire(line) ?: continue
            val lineStart = lineMatch.groupValues[1].toLongOrNull() ?: continue
            val lineDuration = lineMatch.groupValues[2].toLongOrNull() ?: continue
            val lineEnd = lineStart + lineDuration
            val content = lineMatch.groupValues[3]

            val words = mutableListOf<Pair<Long, String>>()
            val offsets = mutableListOf<Long>()
            val texts = mutableListOf<String>()
            for (wm in wordRegex.findAll(content)) {
                offsets.add(wm.groupValues[1].toLongOrNull() ?: continue)
                texts.add(wm.groupValues[3])
            }
            for (i in offsets.indices) {
                val wordText = texts[i]
                if (wordText.isEmpty()) continue
                words.add((lineStart + offsets[i]) to wordText)
            }
            val fullText = if (words.isNotEmpty()) {
                words.joinToString("") { it.second }
            } else {
                content
            }.trim()
            if (fullText.isEmpty()) continue
            out.add(
                EngineSupport.lrcTimestamp(lineStart) + if (words.isEmpty()) {
                    fullText
                } else {
                    val sb = StringBuilder()
                    for ((index, word) in words.withIndex()) {
                        val wordEnd = if (index < words.size - 1) words[index + 1].first else lineEnd
                        if (wordEnd > word.first) {
                            sb.append("<${EngineSupport.lrcTimestamp(word.first).removeSurrounding("[", "]")}>$wordText")
                            sb.append(word.second)
                        }
                    }
                    sb.toString()
                }
            )
        }
        return out.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }
}
