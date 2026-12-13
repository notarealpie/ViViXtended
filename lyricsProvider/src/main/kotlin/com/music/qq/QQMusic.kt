/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.qq

import com.music.lyricsprovider.EngineSupport
import com.music.lyricsprovider.model.ProviderCandidate
import io.ktor.http.ContentType
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.InflaterInputStream
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * QQ Music lyrics (direct). Search via musicu.fcg (with the web search as
 * fallback), then fetch PlayLyricInfo: the lyric payload is either
 * triple-DES/zlib-encrypted QRC (word timings) or base64 plain LRC.
 * Translations/romanizations are ignored.
 */
object QQMusic {

    private const val MUSICU_URL = "https://u.y.qq.com/cgi-bin/musicu.fcg"
    private const val SHU6_URL = "https://shu6.y.qq.com/cgi-bin/musicu.fcg"
    private const val WEB_SEARCH_URL = "https://c.y.qq.com/soso/fcgi-bin/search_for_qq_cp"
    private const val QRC_KEY = "!@#)(*\$%123ZXC!@!@#)(NHL"

    private val client by lazy { EngineSupport.httpClient() }

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): Result<String> = runCatching {
        getCandidates(title, artist, durationSec, album).firstOrNull()?.lyrics
            ?: throw IllegalStateException("No QQ lyrics")
    }

    suspend fun getCandidates(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<ProviderCandidate> {
        if (title.isBlank() || artist.isBlank()) return emptyList()
        val keyword = "$artist $title"
        val songs = searchAll(keyword, title, artist, durationSec, album)
        val results = mutableListOf<ProviderCandidate>()
        for (song in songs) {
            if (results.size >= 5) break
            val lyrics = fetchLyrics(song) ?: continue
            results.add(
                ProviderCandidate(
                    lyrics = lyrics,
                    sourceTitle = song.title,
                    sourceArtist = song.singers,
                    sourceDurationSec = song.interval,
                    sourceAlbum = song.album,
                )
            )
        }
        return results
    }

    private data class Song(
        val id: Long,
        val mid: String,
        val title: String,
        val singers: String,
        val album: String?,
        val interval: Int,
    )

    private fun musicuComm(): JSONObject = JSONObject()
        .put("ct", "11")
        .put("cv", "1003006")
        .put("v", "1003006")
        .put("os_ver", "15")
        .put("phonetype", "24122RKC7C")
        .put("tmeAppID", "qqmusiclight")
        .put("nettype", "NETWORK_WIFI")

    private suspend fun searchAll(
        keyword: String,
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<Song> {
        for (url in listOf(MUSICU_URL, SHU6_URL)) {
            val raw = runCatching { musicuSearch(url, keyword) }.getOrNull()
            if (!raw.isNullOrEmpty()) {
                return gateSort(expandGrpTree(raw), title, artist, durationSec, album)
            }
        }
        val webRaw = runCatching { webSearch(keyword) }.getOrNull()
        if (!webRaw.isNullOrEmpty()) {
            return gateSort(expandGrpTree(webRaw), title, artist, durationSec, album)
        }
        return emptyList()
    }

    private fun scoreSong(
        song: Song,
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): Int = EngineSupport.evidenceScore(
        title, artist, durationSec, album,
        song.title, song.singers, song.interval, song.album,
    )

    private fun gateSort(
        items: List<Song>,
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<Song> {
        val sorted = items.sortedByDescending { scoreSong(it, title, artist, durationSec, album) }
        val passed = sorted.filter { scoreSong(it, title, artist, durationSec, album) >= 2 }
        return passed.ifEmpty { sorted.take(1) }
    }

    private suspend fun musicuSearch(url: String, keyword: String): List<JSONObject> {
        val param = JSONObject()
            .put("search_id", System.currentTimeMillis())
            .put("remoteplace", "search.android.keyboard")
            .put("query", keyword)
            .put("search_type", 0)
            .put("num_per_page", 5)
            .put("page_num", 1)
            .put("highlight", 0)
            .put("nqc_flag", 0)
            .put("page_id", 1)
            .put("grp", 1)
        val req0 = JSONObject()
            .put("module", "music.search.SearchCgiService")
            .put("method", "DoSearchForQQMusicLite")
            .put("param", param)
        val payload = JSONObject().put("comm", musicuComm()).put("req_0", req0)
        val text = EngineSupport.postText(
            client, url, payload.toString(),
            contentType = ContentType.Application.Json,
        ) ?: return emptyList()
        val response = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
        val body = response.optJSONObject("req_0")?.optJSONObject("data")
            ?.optJSONObject("body") ?: return emptyList()
        val items = body.optJSONArray("item_song") ?: return emptyList()
        return (0 until items.length()).mapNotNull { items.optJSONObject(it) }
    }

    private suspend fun webSearch(keyword: String): List<JSONObject> {
        val url = "$WEB_SEARCH_URL?format=json&aggr=1&w=${EngineSupport.encode(keyword)}&n=5&p=1"
        val text = EngineSupport.getText(
            client, url,
            mapOf("Referer" to "https://y.qq.com/", "User-Agent" to "Mozilla/5.0"),
        ) ?: return emptyList()
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
        val list = root.optJSONObject("data")?.optJSONObject("song")?.optJSONArray("list")
            ?: return emptyList()
        val normalized = mutableListOf<JSONObject>()
        for (i in 0 until list.length()) {
            val raw = list.optJSONObject(i) ?: continue
            val item = JSONObject()
                .put("id", raw.optLong("songid", 0L))
                .put("mid", raw.optString("songmid", ""))
                .put("title", raw.optString("songname", ""))
                .put("singer", raw.optJSONArray("singer") ?: JSONArray())
                .put("album", JSONObject().put("name", raw.optString("albumname", "")))
                .put("interval", raw.optInt("interval", 0))
            raw.optJSONArray("grp")?.let { item.put("grp", it) }
            normalized.add(item)
        }
        return normalized
    }

    private fun expandGrpTree(items: List<JSONObject>): List<Song> {
        val result = mutableListOf<Song>()
        val seen = mutableSetOf<Long>()
        fun collect(node: JSONObject?) {
            if (node == null) return
            val id = node.optLong("id", -1L)
            if (id <= 0 || !seen.add(id)) return
            result.add(mapSong(node))
            val grp = node.optJSONArray("grp") ?: return
            for (i in 0 until grp.length()) collect(grp.optJSONObject(i))
        }
        items.forEach { collect(it) }
        return result
    }

    private fun mapSong(item: JSONObject): Song {
        val singers = mutableListOf<String>()
        item.optJSONArray("singer")?.let { array ->
            for (i in 0 until array.length()) {
                array.optJSONObject(i)?.optString("name", "")
                    ?.takeIf { it.isNotEmpty() }?.let { singers.add(it) }
            }
        }
        return Song(
            id = item.optLong("id", 0L),
            mid = item.optString("mid", ""),
            title = item.optString("title", ""),
            singers = singers.joinToString("/"),
            album = item.optJSONObject("album")?.optString("name", "")?.ifBlank { null },
            interval = item.optInt("interval", 0),
        )
    }

    private suspend fun fetchLyrics(song: Song): String? {
        val data = fetchLyricData(song) ?: return null
        val original = decodeQqLyricPayload(data.optString("lyric", ""))
        if (original.isBlank()) return null
        return parseDecodedPayload(original)
    }

    private suspend fun fetchLyricData(song: Song): JSONObject? {
        fun base64Text(value: String): String =
            Base64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))

        val param = JSONObject()
            .put("songID", song.id)
            .put("songName", base64Text(song.title))
            .put("albumName", base64Text(song.album.orEmpty()))
            .put("singerName", base64Text(song.singers))
            .put("crypt", 1)
            .put("qrc", 1)
            .put("trans", 1)
            .put("roma", 1)
            .put("cv", 2111)
            .put("ct", 19)
            .put("lrc_t", 0)
            .put("qrc_t", 0)
            .put("roma_t", 0)
            .put("trans_t", 0)
            .put("type", 0)
            .put("interval", song.interval)
        val req0 = JSONObject()
            .put("module", "music.musichallSong.PlayLyricInfo")
            .put("method", "GetPlayLyricInfo")
            .put("param", param)
        val payload = JSONObject().put("comm", musicuComm()).put("req_0", req0)
        val text = EngineSupport.postText(
            client, MUSICU_URL, payload.toString(),
            contentType = ContentType.Application.Json,
        ) ?: return null
        val response = runCatching { JSONObject(text) }.getOrNull() ?: return null
        return response.optJSONObject("req_0")?.optJSONObject("data")
    }

    /**
     * QRC payloads are triple-DES-EDE encrypted then zlib compressed;
     * plain LRC payloads are base64 instead. Standard JCE DESede matches
     * the web client's key order (K1||K2||K3 as in [QRC_KEY]).
     */
    private fun decodeQqLyricPayload(raw: String): String {
        if (raw.isBlank()) return ""
        val hexBytes = hexToBytes(raw)
        if (hexBytes.isNotEmpty() && hexBytes.size % 8 == 0) {
            val decrypted = runCatching {
                val cipher = Cipher.getInstance("DESede/ECB/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(QRC_KEY.toByteArray(Charsets.UTF_8), "DESede"))
                cipher.doFinal(hexBytes)
            }.getOrNull()
            if (decrypted != null) {
                val inflated = inflate(decrypted)
                if (inflated.isNotEmpty()) return inflated
            }
        }
        return runCatching {
            Base64.getMimeDecoder().decode(raw).toString(Charsets.UTF_8)
        }.getOrDefault(raw)
    }

    private fun hexToBytes(hex: String): ByteArray {
        if (hex.length % 2 != 0) return ByteArray(0)
        val out = ByteArray(hex.length / 2)
        for (i in out.indices) {
            val high = Character.digit(hex[i * 2], 16)
            val low = Character.digit(hex[i * 2 + 1], 16)
            if (high < 0 || low < 0) return ByteArray(0)
            out[i] = ((high shl 4) or low).toByte()
        }
        return out
    }

    private fun inflate(data: ByteArray): String = runCatching {
        InflaterInputStream(ByteArrayInputStream(data)).use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
            }
            out.toString(Charsets.UTF_8.name())
        }
    }.getOrDefault("")

    private fun decodeXmlEntities(text: String): String {
        val numeric = Regex("&#(\\d+);")
        val decoded = numeric.replace(text) { match ->
            match.groupValues[1].toIntOrNull()?.let { String(Character.toChars(it)) }
                ?: match.value
        }
        return decoded
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
    }

    private fun unwrapQrcXml(payload: String): String {
        val match = Regex("<Lyric_1 LyricType=\"1\" LyricContent=\"([\\s\\S]*?)\"/>").find(payload)
        return if (match != null) decodeXmlEntities(match.groupValues[1]) else payload
    }

    /**
     * Parses decoded QQ payloads: QRC XML/text (`[start,duration](offset,
     * duration)word...`, word offsets absolute) to rich-sync LRC, applying
     * any `[offset:]` tag. Falls back to the raw text when it already
     * looks like standard LRC.
     */
    private fun parseDecodedPayload(originalPayload: String): String? {
        val original = unwrapQrcXml(originalPayload)
        var offsetMs = 0L
        val metaRegex = Regex("^\\[([A-Za-z]+):(.*)]$")
        for (rawLine in original.split(Regex("\\r?\\n"))) {
            val match = metaRegex.matchEntire(rawLine.trim()) ?: continue
            if (match.groupValues[1].equals("offset", ignoreCase = true)) {
                offsetMs = match.groupValues[2].trim().toLongOrNull() ?: 0L
            }
        }

        val qrc = parseQrcFormat(original)
        val rendered = when {
            !qrc.isNullOrEmpty() -> qrc
            Regex("\\[\\d+:\\d+[:.]\\d+\\]").containsMatchIn(original) -> original.trim()
            else -> return null
        }
        return EngineSupport.shiftLrcTimestamps(rendered, offsetMs).takeIf { it.isNotBlank() }
    }

    private fun parseQrcFormat(text: String): String? {
        val lineRegex = Regex("^\\[(\\d+),(\\d+)](.*)$")
        val wordRegex = Regex("\\((\\d+),(\\d+)\\)")
        val metaRegex = Regex("^\\[([A-Za-z]+):(.*)]$")
        data class ParsedLine(val start: Long, val rendered: String)
        val lines = mutableListOf<ParsedLine>()

        for (rawLine in text.split(Regex("\\r?\\n"))) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (metaRegex.matchEntire(line) != null) continue
            val lineMatch = lineRegex.matchEntire(line) ?: continue
            val lineStart = lineMatch.groupValues[1].toLongOrNull() ?: continue
            val lineDuration = lineMatch.groupValues[2].toLongOrNull() ?: continue
            val lineEnd = lineStart + lineDuration
            val content = lineMatch.groupValues[3]
            if (content.contains("//")) continue

            // QRC tags trail their word text: the segment before each
            // (offset,duration) tag belongs to that tag's word. Offsets
            // are absolute from song start.
            val offsets = mutableListOf<Long>()
            val texts = mutableListOf<String>()
            var prevEnd = 0
            for (match in wordRegex.findAll(content)) {
                offsets.add(match.groupValues[1].toLongOrNull() ?: continue)
                texts.add(content.substring(prevEnd, match.range.first))
                prevEnd = match.range.last + 1
            }
            if (offsets.isNotEmpty()) {
                texts.add(content.substring(prevEnd))
            }

            val words = mutableListOf<Pair<Long, String>>()
            for (i in offsets.indices) {
                val wordText = texts.getOrNull(i).orEmpty()
                if (wordText.isEmpty()) continue
                val trimmed = wordText.trim()
                if (trimmed.isEmpty()) continue
                val renderedText = trimmed + if (wordText.last().isWhitespace()) " " else ""
                words.add(offsets[i] to renderedText)
            }

            val renderedLine = StringBuilder(EngineSupport.lrcTimestamp(lineStart))
            if (words.isNotEmpty()) {
                for ((wordStart, wordText) in words) {
                    renderedLine.append("<")
                    renderedLine.append(
                        EngineSupport.lrcTimestamp(wordStart).removeSurrounding("[", "]")
                    )
                    renderedLine.append(">")
                    renderedLine.append(wordText)
                }
            } else {
                val stripped = wordRegex.replace(content, "").trim()
                if (stripped.isEmpty()) continue
                renderedLine.append(stripped)
            }
            lines.add(ParsedLine(lineStart, renderedLine.toString()))
        }
        if (lines.isEmpty()) return null
        return lines.sortedBy { it.start }.joinToString("\n") { it.rendered }
    }
}
