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

/**
 * QQ Music lyrics (direct). Search via musicu.fcg (with web/smartbox search
 * as fallback), then fetch PlayLyricInfo: the lyric payload is either
 * custom triple-DES/zlib-encrypted QRC (word timings) or base64 plain LRC.
 * Translations/romanizations are ignored.
 */
object QQMusic {

    private const val MUSICU_URL = "https://u.y.qq.com/cgi-bin/musicu.fcg"
    private const val SHU6_URL = "https://shu6.y.qq.com/cgi-bin/musicu.fcg"
    private const val WEB_SEARCH_URL = "https://c.y.qq.com/soso/fcgi-bin/search_for_qq_cp"
    private const val SMARTBOX_URL = "https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg"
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
        val cleanArtist = EngineSupport.cleanArtist(artist).ifBlank { artist.trim() }
        val smartKeywords = listOf(keyword, "$cleanArtist ${title.trim()}").distinct()
        for (kw in smartKeywords) {
            val smartRaw = runCatching { smartboxSearch(kw) }.getOrNull()
            if (!smartRaw.isNullOrEmpty()) {
                return gateSort(expandGrpTree(smartRaw), title, artist, durationSec, album)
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

    private suspend fun smartboxSearch(keyword: String): List<JSONObject> {
        val url = "$SMARTBOX_URL?key=${EngineSupport.encode(keyword)}&format=json&inCharset=utf-8&outCharset=utf-8"
        val text = EngineSupport.getText(
            client, url,
            mapOf("Referer" to "https://y.qq.com/", "User-Agent" to "Mozilla/5.0"),
        ) ?: return emptyList()
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
        val list = root.optJSONObject("data")?.optJSONObject("song")?.optJSONArray("itemlist")
            ?: return emptyList()
        val normalized = mutableListOf<JSONObject>()
        for (i in 0 until list.length()) {
            val raw = list.optJSONObject(i) ?: continue
            val id = raw.optString("id", "").toLongOrNull() ?: raw.optLong("id", 0L)
            if (id <= 0L) continue
            val singerName = raw.optString("singer", "")
            val singers = JSONArray()
            if (singerName.isNotBlank()) singers.put(JSONObject().put("name", singerName))
            normalized.add(
                JSONObject()
                    .put("id", id)
                    .put("mid", raw.optString("mid", ""))
                    .put("title", raw.optString("name", ""))
                    .put("singer", singers)
                    .put("interval", 0)
            )
        }
        return normalized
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
     * QRC payloads are encrypted with QQ's custom triple-DES-EDE (custom S-box
     * and reversed key order K3, K2, K1) then zlib compressed; plain LRC
     * payloads are base64 encoded instead.
     */
    private fun decodeQqLyricPayload(raw: String): String {
        if (raw.isBlank()) return ""
        val hexBytes = hexToBytes(raw)
        if (hexBytes.isNotEmpty() && hexBytes.size % 8 == 0) {
            val inflated = inflate(tripleDesEcbDecrypt(hexBytes, QRC_KEY))
            if (inflated.isNotEmpty()) return inflated
        }
        return runCatching {
            Base64.getMimeDecoder().decode(raw).toString(Charsets.UTF_8)
        }.getOrDefault(raw)
    }

    private val qrcSbox = arrayOf(
        intArrayOf(14, 4, 13, 1, 2, 15, 11, 8, 3, 10, 6, 12, 5, 9, 0, 7, 0, 15, 7, 4, 14, 2, 13, 1, 10, 6, 12, 11, 9, 5, 3, 8, 4, 1, 14, 8, 13, 6, 2, 11, 15, 12, 9, 7, 3, 10, 5, 0, 15, 12, 8, 2, 4, 9, 1, 7, 5, 11, 3, 14, 10, 0, 6, 13),
        intArrayOf(15, 1, 8, 14, 6, 11, 3, 4, 9, 7, 2, 13, 12, 0, 5, 10, 3, 13, 4, 7, 15, 2, 8, 15, 12, 0, 1, 10, 6, 9, 11, 5, 0, 14, 7, 11, 10, 4, 13, 1, 5, 8, 12, 6, 9, 3, 2, 15, 13, 8, 10, 1, 3, 15, 4, 2, 11, 6, 7, 12, 0, 5, 14, 9),
        intArrayOf(10, 0, 9, 14, 6, 3, 15, 5, 1, 13, 12, 7, 11, 4, 2, 8, 13, 7, 0, 9, 3, 4, 6, 10, 2, 8, 5, 14, 12, 11, 15, 1, 13, 6, 4, 9, 8, 15, 3, 0, 11, 1, 2, 12, 5, 10, 14, 7, 1, 10, 13, 0, 6, 9, 8, 7, 4, 15, 14, 3, 11, 5, 2, 12),
        intArrayOf(7, 13, 14, 3, 0, 6, 9, 10, 1, 2, 8, 5, 11, 12, 4, 15, 13, 8, 11, 5, 6, 15, 0, 3, 4, 7, 2, 12, 1, 10, 14, 9, 10, 6, 9, 0, 12, 11, 7, 13, 15, 1, 3, 14, 5, 2, 8, 4, 3, 15, 0, 6, 10, 10, 13, 8, 9, 4, 5, 11, 12, 7, 2, 14),
        intArrayOf(2, 12, 4, 1, 7, 10, 11, 6, 8, 5, 3, 15, 13, 0, 14, 9, 14, 11, 2, 12, 4, 7, 13, 1, 5, 0, 15, 10, 3, 9, 8, 6, 4, 2, 1, 11, 10, 13, 7, 8, 15, 9, 12, 5, 6, 3, 0, 14, 11, 8, 12, 7, 1, 14, 2, 13, 6, 15, 0, 9, 10, 4, 5, 3),
        intArrayOf(12, 1, 10, 15, 9, 2, 6, 8, 0, 13, 3, 4, 14, 7, 5, 11, 10, 15, 4, 2, 7, 12, 9, 5, 6, 1, 13, 14, 0, 11, 3, 8, 9, 14, 15, 5, 2, 8, 12, 3, 7, 0, 4, 10, 1, 13, 11, 6, 4, 3, 2, 12, 9, 5, 15, 10, 11, 14, 1, 7, 6, 0, 8, 13),
        intArrayOf(4, 11, 2, 14, 15, 0, 8, 13, 3, 12, 9, 7, 5, 10, 6, 1, 13, 0, 11, 7, 4, 9, 1, 10, 14, 3, 5, 12, 2, 15, 8, 6, 1, 4, 11, 13, 12, 3, 7, 14, 10, 15, 6, 8, 0, 5, 9, 2, 6, 11, 13, 8, 1, 4, 10, 7, 9, 5, 0, 15, 14, 2, 3, 12),
        intArrayOf(13, 2, 8, 4, 6, 15, 11, 1, 10, 9, 3, 14, 5, 0, 12, 7, 1, 15, 13, 8, 10, 3, 7, 4, 12, 5, 6, 11, 0, 14, 9, 2, 7, 11, 4, 1, 9, 12, 14, 2, 0, 6, 10, 13, 15, 3, 5, 8, 2, 1, 14, 7, 4, 10, 8, 13, 15, 12, 9, 0, 3, 5, 6, 11),
    )

    private fun tripleDesEcbDecrypt(data: ByteArray, key: String): ByteArray {
        if (data.isEmpty() || data.size % 8 != 0) return ByteArray(0)
        val keyBytes = key.toByteArray(Charsets.UTF_8)
        val k3 = qrcKeySchedule(keyBytes.copyOfRange(16, 24), decrypt = true)
        val k2 = qrcKeySchedule(keyBytes.copyOfRange(8, 16), decrypt = false)
        val k1 = qrcKeySchedule(keyBytes.copyOfRange(0, 8), decrypt = true)
        val schedules = arrayOf(k3, k2, k1)
        val out = ByteArray(data.size)
        var i = 0
        while (i + 8 <= data.size) {
            var block = data.copyOfRange(i, i + 8)
            for (s in schedules) {
                block = qrcCryptBlock(block, s)
            }
            System.arraycopy(block, 0, out, i, 8)
            i += 8
        }
        return out
    }

    private fun qrcBitnum(bytes: ByteArray, b: Int, c: Int): Int {
        val byteIndex = (b / 32) * 4 + 3 - ((b % 32) / 8)
        if (byteIndex >= bytes.size) return 0
        return (((bytes[byteIndex].toInt() and 0xff) ushr (7 - (b % 8))) and 1) shl c
    }

    private fun qrcBitnumIntr(value: Int, b: Int, c: Int): Int =
        ((value ushr (31 - b)) and 1) shl c

    private fun qrcBitnumIntl(value: Int, b: Int, c: Int): Int =
        ((value shl b) and Int.MIN_VALUE) ushr c

    private fun qrcSboxBit(value: Int): Int =
        (value and 32) or ((value and 31) ushr 1) or ((value and 1) shl 4)

    private fun qrcInitialPermutation(input: ByteArray): IntArray {
        val s0 = qrcBitnum(input, 57, 31) or qrcBitnum(input, 49, 30) or qrcBitnum(input, 41, 29) or qrcBitnum(input, 33, 28) or
            qrcBitnum(input, 25, 27) or qrcBitnum(input, 17, 26) or qrcBitnum(input, 9, 25) or qrcBitnum(input, 1, 24) or
            qrcBitnum(input, 59, 23) or qrcBitnum(input, 51, 22) or qrcBitnum(input, 43, 21) or qrcBitnum(input, 35, 20) or
            qrcBitnum(input, 27, 19) or qrcBitnum(input, 19, 18) or qrcBitnum(input, 11, 17) or qrcBitnum(input, 3, 16) or
            qrcBitnum(input, 61, 15) or qrcBitnum(input, 53, 14) or qrcBitnum(input, 45, 13) or qrcBitnum(input, 37, 12) or
            qrcBitnum(input, 29, 11) or qrcBitnum(input, 21, 10) or qrcBitnum(input, 13, 9) or qrcBitnum(input, 5, 8) or
            qrcBitnum(input, 63, 7) or qrcBitnum(input, 55, 6) or qrcBitnum(input, 47, 5) or qrcBitnum(input, 39, 4) or
            qrcBitnum(input, 31, 3) or qrcBitnum(input, 23, 2) or qrcBitnum(input, 15, 1) or qrcBitnum(input, 7, 0)
        val s1 = qrcBitnum(input, 56, 31) or qrcBitnum(input, 48, 30) or qrcBitnum(input, 40, 29) or qrcBitnum(input, 32, 28) or
            qrcBitnum(input, 24, 27) or qrcBitnum(input, 16, 26) or qrcBitnum(input, 8, 25) or qrcBitnum(input, 0, 24) or
            qrcBitnum(input, 58, 23) or qrcBitnum(input, 50, 22) or qrcBitnum(input, 42, 21) or qrcBitnum(input, 34, 20) or
            qrcBitnum(input, 26, 19) or qrcBitnum(input, 18, 18) or qrcBitnum(input, 10, 17) or qrcBitnum(input, 2, 16) or
            qrcBitnum(input, 60, 15) or qrcBitnum(input, 52, 14) or qrcBitnum(input, 44, 13) or qrcBitnum(input, 36, 12) or
            qrcBitnum(input, 28, 11) or qrcBitnum(input, 20, 10) or qrcBitnum(input, 12, 9) or qrcBitnum(input, 4, 8) or
            qrcBitnum(input, 62, 7) or qrcBitnum(input, 54, 6) or qrcBitnum(input, 46, 5) or qrcBitnum(input, 38, 4) or
            qrcBitnum(input, 30, 3) or qrcBitnum(input, 22, 2) or qrcBitnum(input, 14, 1) or qrcBitnum(input, 6, 0)
        return intArrayOf(s0, s1)
    }

    private fun qrcInversePermutation(s0: Int, s1: Int): IntArray {
        val r = IntArray(8)
        r[0] = qrcBitnumIntr(s1, 4, 7) or qrcBitnumIntr(s0, 4, 6) or qrcBitnumIntr(s1, 12, 5) or qrcBitnumIntr(s0, 12, 4) or qrcBitnumIntr(s1, 20, 3) or qrcBitnumIntr(s0, 20, 2) or qrcBitnumIntr(s1, 28, 1) or qrcBitnumIntr(s0, 28, 0)
        r[1] = qrcBitnumIntr(s1, 5, 7) or qrcBitnumIntr(s0, 5, 6) or qrcBitnumIntr(s1, 13, 5) or qrcBitnumIntr(s0, 13, 4) or qrcBitnumIntr(s1, 21, 3) or qrcBitnumIntr(s0, 21, 2) or qrcBitnumIntr(s1, 29, 1) or qrcBitnumIntr(s0, 29, 0)
        r[2] = qrcBitnumIntr(s1, 6, 7) or qrcBitnumIntr(s0, 6, 6) or qrcBitnumIntr(s1, 14, 5) or qrcBitnumIntr(s0, 14, 4) or qrcBitnumIntr(s1, 22, 3) or qrcBitnumIntr(s0, 22, 2) or qrcBitnumIntr(s1, 30, 1) or qrcBitnumIntr(s0, 30, 0)
        r[3] = qrcBitnumIntr(s1, 7, 7) or qrcBitnumIntr(s0, 7, 6) or qrcBitnumIntr(s1, 15, 5) or qrcBitnumIntr(s0, 15, 4) or qrcBitnumIntr(s1, 23, 3) or qrcBitnumIntr(s0, 23, 2) or qrcBitnumIntr(s1, 31, 1) or qrcBitnumIntr(s0, 31, 0)
        r[4] = qrcBitnumIntr(s1, 0, 7) or qrcBitnumIntr(s0, 0, 6) or qrcBitnumIntr(s1, 8, 5) or qrcBitnumIntr(s0, 8, 4) or qrcBitnumIntr(s1, 16, 3) or qrcBitnumIntr(s0, 16, 2) or qrcBitnumIntr(s1, 24, 1) or qrcBitnumIntr(s0, 24, 0)
        r[5] = qrcBitnumIntr(s1, 1, 7) or qrcBitnumIntr(s0, 1, 6) or qrcBitnumIntr(s1, 9, 5) or qrcBitnumIntr(s0, 9, 4) or qrcBitnumIntr(s1, 17, 3) or qrcBitnumIntr(s0, 17, 2) or qrcBitnumIntr(s1, 25, 1) or qrcBitnumIntr(s0, 25, 0)
        r[6] = qrcBitnumIntr(s1, 2, 7) or qrcBitnumIntr(s0, 2, 6) or qrcBitnumIntr(s1, 10, 5) or qrcBitnumIntr(s0, 10, 4) or qrcBitnumIntr(s1, 18, 3) or qrcBitnumIntr(s0, 18, 2) or qrcBitnumIntr(s1, 26, 1) or qrcBitnumIntr(s0, 26, 0)
        r[7] = qrcBitnumIntr(s1, 3, 7) or qrcBitnumIntr(s0, 3, 6) or qrcBitnumIntr(s1, 11, 5) or qrcBitnumIntr(s0, 11, 4) or qrcBitnumIntr(s1, 19, 3) or qrcBitnumIntr(s0, 19, 2) or qrcBitnumIntr(s1, 27, 1) or qrcBitnumIntr(s0, 27, 0)
        for (i in 0 until 8) r[i] = r[i] and 0xff
        return r
    }

    private fun qrcDesF(state: Int, key: IntArray): Int {
        val t1 = qrcBitnumIntl(state, 31, 0) or ((state and -0x10000000) ushr 1) or
            qrcBitnumIntl(state, 4, 5) or qrcBitnumIntl(state, 3, 6) or ((state and 0x0f000000) ushr 3) or
            qrcBitnumIntl(state, 8, 11) or qrcBitnumIntl(state, 7, 12) or ((state and 0x00f00000) ushr 5) or
            qrcBitnumIntl(state, 12, 17) or qrcBitnumIntl(state, 11, 18) or ((state and 0x000f0000) ushr 7) or
            qrcBitnumIntl(state, 16, 23)
        val t2 = qrcBitnumIntl(state, 15, 0) or ((state and 0x0000f000) shl 15) or
            qrcBitnumIntl(state, 20, 5) or qrcBitnumIntl(state, 19, 6) or ((state and 0x00000f00) shl 13) or
            qrcBitnumIntl(state, 24, 11) or qrcBitnumIntl(state, 23, 12) or ((state and 0x000000f0) shl 11) or
            qrcBitnumIntl(state, 28, 17) or qrcBitnumIntl(state, 27, 18) or ((state and 0x0000000f) shl 9) or
            qrcBitnumIntl(state, 0, 23)
        val l0 = ((t1 ushr 24) and 255) xor key[0]
        val l1 = ((t1 ushr 16) and 255) xor key[1]
        val l2 = ((t1 ushr 8) and 255) xor key[2]
        val l3 = ((t2 ushr 24) and 255) xor key[3]
        val l4 = ((t2 ushr 16) and 255) xor key[4]
        val l5 = ((t2 ushr 8) and 255) xor key[5]
        val r = (qrcSbox[0][qrcSboxBit(l0 ushr 2)] shl 28) or
            (qrcSbox[1][qrcSboxBit(((l0 and 3) shl 4) or (l1 ushr 4))] shl 24) or
            (qrcSbox[2][qrcSboxBit(((l1 and 15) shl 2) or (l2 ushr 6))] shl 20) or
            (qrcSbox[3][qrcSboxBit(l2 and 63)] shl 16) or
            (qrcSbox[4][qrcSboxBit(l3 ushr 2)] shl 12) or
            (qrcSbox[5][qrcSboxBit(((l3 and 3) shl 4) or (l4 ushr 4))] shl 8) or
            (qrcSbox[6][qrcSboxBit(((l4 and 15) shl 2) or (l5 ushr 6))] shl 4) or
            qrcSbox[7][qrcSboxBit(l5 and 63)]
        return qrcBitnumIntl(r, 15, 0) or qrcBitnumIntl(r, 6, 1) or qrcBitnumIntl(r, 19, 2) or qrcBitnumIntl(r, 20, 3) or
            qrcBitnumIntl(r, 28, 4) or qrcBitnumIntl(r, 11, 5) or qrcBitnumIntl(r, 27, 6) or qrcBitnumIntl(r, 16, 7) or
            qrcBitnumIntl(r, 0, 8) or qrcBitnumIntl(r, 14, 9) or qrcBitnumIntl(r, 22, 10) or qrcBitnumIntl(r, 25, 11) or
            qrcBitnumIntl(r, 4, 12) or qrcBitnumIntl(r, 17, 13) or qrcBitnumIntl(r, 30, 14) or qrcBitnumIntl(r, 9, 15) or
            qrcBitnumIntl(r, 1, 16) or qrcBitnumIntl(r, 7, 17) or qrcBitnumIntl(r, 23, 18) or qrcBitnumIntl(r, 13, 19) or
            qrcBitnumIntl(r, 31, 20) or qrcBitnumIntl(r, 26, 21) or qrcBitnumIntl(r, 2, 22) or qrcBitnumIntl(r, 8, 23) or
            qrcBitnumIntl(r, 18, 24) or qrcBitnumIntl(r, 12, 25) or qrcBitnumIntl(r, 29, 26) or qrcBitnumIntl(r, 5, 27) or
            qrcBitnumIntl(r, 21, 28) or qrcBitnumIntl(r, 10, 29) or qrcBitnumIntl(r, 3, 30) or qrcBitnumIntl(r, 24, 31)
    }

    private fun qrcKeySchedule(key: ByteArray, decrypt: Boolean): Array<IntArray> {
        val schedule = Array(16) { IntArray(6) }
        val shifts = intArrayOf(1, 1, 2, 2, 2, 2, 2, 2, 1, 2, 2, 2, 2, 2, 2, 1)
        val pc = intArrayOf(56, 48, 40, 32, 24, 16, 8, 0, 57, 49, 41, 33, 25, 17, 9, 1, 58, 50, 42, 34, 26, 18, 10, 2, 59, 51, 43, 35)
        val pd = intArrayOf(62, 54, 46, 38, 30, 22, 14, 6, 61, 53, 45, 37, 29, 21, 13, 5, 60, 52, 44, 36, 28, 20, 12, 4, 27, 19, 11, 3)
        val kc = intArrayOf(13, 16, 10, 23, 0, 4, 2, 27, 14, 5, 20, 9, 22, 18, 11, 3, 25, 7, 15, 6, 26, 19, 12, 1, 40, 51, 30, 36, 46, 54, 29, 39, 50, 44, 32, 47, 43, 48, 38, 55, 33, 52, 45, 41, 49, 35, 28, 31)
        var c = 0
        var d = 0
        for (i in 0 until 28) {
            c += qrcBitnum(key, pc[i], 31 - i)
            d += qrcBitnum(key, pd[i], 31 - i)
        }
        for (i in 0 until 16) {
            c = ((c shl shifts[i]) or (c ushr (28 - shifts[i]))) and -16
            d = ((d shl shifts[i]) or (d ushr (28 - shifts[i]))) and -16
            val idx = if (decrypt) 15 - i else i
            for (j in 0 until 24) {
                schedule[idx][j / 8] = schedule[idx][j / 8] or qrcBitnumIntr(c, kc[j], 7 - (j % 8))
            }
            for (j in 24 until 48) {
                schedule[idx][j / 8] = schedule[idx][j / 8] or qrcBitnumIntr(d, kc[j] - 27, 7 - (j % 8))
            }
        }
        return schedule
    }

    private fun qrcCryptBlock(input: ByteArray, schedule: Array<IntArray>): ByteArray {
        val ip = qrcInitialPermutation(input)
        var s0 = ip[0]
        var s1 = ip[1]
        for (i in 0 until 15) {
            val previous = s1
            s1 = qrcDesF(s1, schedule[i]) xor s0
            s0 = previous
        }
        s0 = qrcDesF(s1, schedule[15]) xor s0
        val inv = qrcInversePermutation(s0, s1)
        return ByteArray(8) { inv[it].toByte() }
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
                if (trimmed.isEmpty()) {
                    if (words.isNotEmpty() && !words.last().second.endsWith(" ")) {
                        val last = words.removeAt(words.lastIndex)
                        words.add(last.first to (last.second + " "))
                    }
                    continue
                }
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
