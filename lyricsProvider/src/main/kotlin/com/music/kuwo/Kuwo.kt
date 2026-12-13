/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.kuwo

import com.music.lyricsprovider.EngineSupport
import com.music.lyricsprovider.model.ProviderCandidate
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.util.Base64
import java.util.zip.InflaterInputStream

/**
 * Kuwo lyrics. Search via search.kuwo.cn, then fetch word-timed lyrics
 * from newlyric.kuwo.cn (XOR-"yeelion" encrypted, zlib+base64 payload)
 * with the mobile songinfoandlrc endpoint as line-synced fallback.
 * Word timings are converted to rich-sync LRC.
 */
object Kuwo {

    private const val SEARCH_URL = "https://search.kuwo.cn/r.s"
    private const val LYRIC_URL = "https://newlyric.kuwo.cn/newlyric.lrc"
    private const val MOBILE_LYRIC_URL = "https://m.kuwo.cn/newh5/singles/songinfoandlrc"

    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    private val XOR_KEY = "yeelion".toByteArray(Charsets.UTF_8)
    private val GB18030: Charset = Charset.forName("GB18030")

    private val client by lazy { EngineSupport.httpClient() }

    private val headers = mapOf(
        "User-Agent" to USER_AGENT,
        "Referer" to "https://www.kuwo.cn/",
    )

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): Result<String> = runCatching {
        getCandidates(title, artist, durationSec, album).firstOrNull()?.lyrics
            ?: throw IllegalStateException("No Kuwo lyrics")
    }

    suspend fun getCandidates(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<ProviderCandidate> {
        if (title.isBlank() || artist.isBlank()) return emptyList()
        val hits = search(title, artist, durationSec, album)
        if (hits.isEmpty()) return emptyList()
        return coroutineScope {
            hits.map { hit ->
                async {
                    val lyrics = fetchLyrics(hit.musicId) ?: return@async null
                    ProviderCandidate(
                        lyrics = lyrics,
                        sourceTitle = hit.title,
                        sourceArtist = hit.artist,
                        sourceDurationSec = hit.durationSec,
                        sourceAlbum = hit.album,
                    )
                }
            }.awaitAll().filterNotNull()
        }
    }

    private data class SearchHit(
        val musicId: String,
        val title: String,
        val artist: String,
        val album: String?,
        val durationSec: Int,
        val score: Int,
    )

    private suspend fun search(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<SearchHit> {
        val keyword = EngineSupport.encode("$artist $title")
        val url = "$SEARCH_URL?all=$keyword&ft=music&rformat=json&encoding=utf8&pcjson=1&rn=20&pn=0"
        val text = EngineSupport.getText(
            client, url,
            headers + ("Accept" to "application/json, text/plain, */*"),
        ) ?: return emptyList()
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
        val abslist = root.optJSONArray("abslist") ?: return emptyList()

        val seenIds = mutableSetOf<String>()
        val scored = mutableListOf<SearchHit>()
        for (i in 0 until abslist.length()) {
            val item = abslist.optJSONObject(i) ?: continue
            var musicId = item.optString("DC_TARGETID", "")
            if (musicId.isEmpty()) musicId = item.optString("MUSICRID", "")
            musicId = musicId.filter { it.isDigit() }
            if (musicId.isEmpty() || !seenIds.add(musicId)) continue
            val hitTitle = item.optString("SONGNAME", "").ifBlank { item.optString("NAME", "") }
            val hitArtist = item.optString("ARTIST", "")
            val hitAlbum = item.optString("ALBUM", "").ifBlank { null }
            val hitDuration = item.optInt("DURATION", 0)
            val score = EngineSupport.evidenceScore(
                title, artist, durationSec, album,
                hitTitle, hitArtist, hitDuration, hitAlbum,
            )
            if (score < 2) continue
            scored.add(SearchHit(musicId, hitTitle, hitArtist, hitAlbum, hitDuration, score))
        }
        return scored.sortedByDescending { it.score }.take(5)
    }

    private suspend fun fetchLyrics(musicId: String): String? {
        fetchEncryptedLyrics(musicId)?.let { encrypted ->
            parseKuwoLrc(encrypted)?.let { return it }
        }
        return fetchMobileLyrics(musicId)
    }

    private suspend fun fetchEncryptedLyrics(musicId: String): String? {
        val params = "user=12345,web,web,web&requester=localhost&req=1&rid=MUSIC_$musicId&lrcx=1"
        val encoded = Base64.getEncoder().encodeToString(xorYeelion(params.toByteArray(Charsets.UTF_8)))
        val raw = EngineSupport.getBytes(
            client,
            "$LYRIC_URL?$encoded",
            headers + ("Accept" to "*/*"),
        ) ?: return null
        return decryptLyrics(raw)
    }

    private suspend fun fetchMobileLyrics(musicId: String): String? {
        val url = "$MOBILE_LYRIC_URL?musicId=${EngineSupport.encode(musicId)}"
        val text = EngineSupport.getText(
            client, url,
            headers + ("Accept" to "application/json"),
        ) ?: return null
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val lrclist = root.optJSONObject("data")?.optJSONArray("lrclist") ?: return null
        if (lrclist.length() == 0) return null

        data class Line(val timeMs: Long, val text: String)
        val lines = mutableListOf<Line>()
        for (i in 0 until lrclist.length()) {
            val item = lrclist.optJSONObject(i) ?: continue
            val lineText = item.optString("lineLyric", item.optString("lyric", ""))
                .replace(Regex("<[^>]*>"), "").trim()
            if (lineText.isEmpty()) continue
            val seconds = item.optString("time", "").toDoubleOrNull() ?: continue
            if (!seconds.isFinite()) continue
            lines.add(Line((seconds * 1000).toLong(), lineText))
        }
        if (lines.isEmpty()) return null
        return lines.sortedBy { it.timeMs }
            .joinToString("\n") { "${EngineSupport.lrcTimestamp(it.timeMs)}${it.text}" }
    }

    private fun xorYeelion(bytes: ByteArray): ByteArray =
        ByteArray(bytes.size) { i -> (bytes[i].toInt() xor XOR_KEY[i % XOR_KEY.size].toInt()).toByte() }

    private fun decryptLyrics(raw: ByteArray): String? {
        if (raw.isEmpty()) return null
        val head = String(raw.copyOfRange(0, minOf(10, raw.size)), Charsets.ISO_8859_1)
        if (!head.equals("tp=content", ignoreCase = true)) return null
        var headerEnd = -1
        for (j in 0 until raw.size - 3) {
            if (raw[j] == 13.toByte() && raw[j + 1] == 10.toByte() &&
                raw[j + 2] == 13.toByte() && raw[j + 3] == 10.toByte()
            ) {
                headerEnd = j + 4
                break
            }
        }
        if (headerEnd < 0) return null
        val inflated = runCatching {
            InflaterInputStream(ByteArrayInputStream(raw, headerEnd, raw.size - headerEnd)).use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
                out.toString(Charsets.UTF_8.name())
            }
        }.getOrNull() ?: return null
        if (inflated.isBlank()) return null
        val payload = runCatching { Base64.getMimeDecoder().decode(inflated.trim()) }.getOrNull()
            ?: return null
        if (payload.isEmpty()) return null
        return String(xorYeelion(payload), GB18030)
    }

    private fun parseScale(text: String): Pair<Int, Int> {
        val match = Regex("\\[kuwo:(\\d+)]").find(text) ?: return 1 to 1
        val value = match.groupValues[1].toIntOrNull(8) ?: return 1 to 1
        val first = value / 10
        val second = value % 10
        return if (first == 0 || second == 0) 1 to 1 else first to second
    }

    /**
     * Converts Kuwo's word-timed LRC (`<startOffset,duration>` word tags with
     * the `[kuwo:xy]` octal scale and `[offset:]` tag) to rich-sync LRC.
     * Translation lines (starting `<0,0>` with CJK text) are dropped.
     */
    private fun parseKuwoLrc(text: String?): String? {
        if (text.isNullOrEmpty()) return null
        val (scale0, scale1) = parseScale(text)
        var fileOffsetMs = 0L
        val tagLine = Regex("^\\[([A-Za-z]+):([^\\]]*)]$")
        val timeLine = Regex("^\\[(\\d{2}):(\\d{2})\\.(\\d{2,3})\\](.*)$")
        val wordTag = Regex("<(-?\\d+),(-?\\d+)>([^<]*)")
        val cjk = Regex("[\\u4e00-\\u9fa5]")

        data class RawLine(val start: Long, val text: String, val words: List<Triple<Long, Long, String>>)
        val rawLines = mutableListOf<RawLine>()

        for (rawLine in text.split(Regex("\\r?\\n"))) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val tag = tagLine.matchEntire(line)
            if (tag != null) {
                if (tag.groupValues[1].equals("offset", ignoreCase = true)) {
                    fileOffsetMs = -(tag.groupValues[2].trim().toLongOrNull() ?: 0L)
                }
                continue
            }
            val timeMatch = timeLine.matchEntire(line) ?: continue
            val minutes = timeMatch.groupValues[1].toLong()
            val seconds = timeMatch.groupValues[2].toLong()
            val frac = timeMatch.groupValues[3]
            val millis = if (frac.length == 2) frac.toLong() * 10 else frac.toLong()
            val start = minutes * 60000L + seconds * 1000L + millis
            val content = timeMatch.groupValues[4]
            val plain = content.replace(Regex("<[^>]*>"), "").trim()
            if (plain.isEmpty()) continue
            if (content.trim().startsWith("<0,0>") && cjk.containsMatchIn(content)) continue

            val words = mutableListOf<Triple<Long, Long, String>>()
            for (wm in wordTag.findAll(content)) {
                val p1 = wm.groupValues[1].toIntOrNull() ?: continue
                val p2 = wm.groupValues[2].toIntOrNull() ?: continue
                val wordText = wm.groupValues[3]
                if (wordText.isEmpty()) continue
                val wordStart = start + kotlin.math.abs((p1 + p2) / (scale0 * 2))
                var wordEnd = wordStart + kotlin.math.abs((p1 - p2) / (scale1 * 2))
                if (wordEnd <= wordStart) wordEnd = wordStart + 80
                words.add(Triple(wordStart, wordEnd, wordText))
            }
            rawLines.add(RawLine(start, plain, words))
        }

        val sorted = rawLines.sortedBy { it.start }.distinctBy { "${it.start}|${it.text}" }
        if (sorted.isEmpty()) return null
        return sorted.joinToString("\n") { raw ->
            val shiftedStart = (raw.start + fileOffsetMs).coerceAtLeast(0L)
            val head = EngineSupport.lrcTimestamp(shiftedStart)
            if (raw.words.isEmpty()) {
                head + raw.text
            } else {
                head + raw.words.joinToString("") { (wordStart, _, wordText) ->
                    val shiftedWord = (wordStart + fileOffsetMs).coerceAtLeast(0L)
                    "<${EngineSupport.lrcTimestamp(shiftedWord).removeSurrounding("[", "]")}>$wordText"
                }
            }
        }
    }
}
