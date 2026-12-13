/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.netease

import com.music.lyricsprovider.EngineSupport
import com.music.lyricsprovider.model.ProviderCandidate
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random

/**
 * NetEase Cloud Music lyrics via the EAPI endpoint (AES-128-ECB with the
 * public desktop app key), which exposes word-synced YRC lyrics when
 * available, otherwise line-synced LRC. Search falls back to the plain
 * cloudsearch web endpoint. Translations/romanizations are ignored.
 */
object NetEase {

    private const val EAPI_HOST = "https://interface.music.163.com"
    private const val EAPI_KEY = "e82ckenh8dichen8"
    private const val REGISTER_PATH = "/eapi/register/anonimous"

    private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; WOW64) " +
        "AppleWebKit/537.36 (KHTML, like Gecko) Safari/537.36 Chrome/91.0.4472.164 " +
        "NeteaseMusicDesktop/3.1.3.203419"
    private const val APP_VER = "3.1.3.203419"
    private const val DEVICEID_XOR_KEY = "3go8&\$8*3*3h0k(2)2"

    private val MOTHERBOARD_MODES = listOf(
        "MS-iCraft B760M WIFI", "ASUS ROG STRIX Z790", "MSI MAG B550 TOMAHAWK",
        "ASRock X670E Taichi", "GIGABYTE Z790 AORUS ELITE",
    )

    private val deviceId: String = randomChars(32, "0123456789abcdef")
    private val clientSign: String = generateClientSign()
    private val osver: String =
        "Microsoft-Windows-10--build-${20000 + Random.nextInt(10000)}-64bit"
    private val mode: String = MOTHERBOARD_MODES[Random.nextInt(MOTHERBOARD_MODES.size)]

    private val cookieJar = ConcurrentHashMap<String, String>()
    private val initMutex = Mutex()

    @Volatile
    private var initialized = false

    private val client by lazy { EngineSupport.httpClient() }

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): Result<String> = runCatching {
        getCandidates(title, artist, durationSec, album).firstOrNull()?.lyrics
            ?: throw IllegalStateException("No NetEase lyrics")
    }

    suspend fun getCandidates(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<ProviderCandidate> {
        if (title.isBlank() || artist.isBlank()) return emptyList()
        val keyword = "$title $artist"
        val songs = searchAll(keyword, title, artist, durationSec, album)
        val results = mutableListOf<ProviderCandidate>()
        for (song in songs) {
            if (results.size >= 5) break
            val lyrics = fetchLyrics(song) ?: continue
            results.add(
                ProviderCandidate(
                    lyrics = lyrics,
                    sourceTitle = song.title,
                    sourceArtist = song.artist,
                    sourceDurationSec = song.durationSec,
                    sourceAlbum = song.album,
                )
            )
        }
        return results
    }

    private data class Song(
        val id: Long,
        val title: String,
        val artist: String,
        val album: String?,
        val durationSec: Int,
    )

    private suspend fun searchAll(
        keyword: String,
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<Song> {
        val candidates = try {
            searchByEapi(keyword)
        } catch (e: Exception) {
            runCatching { searchByCloudSearch(keyword) }.getOrDefault(emptyList())
        }
        if (candidates.isEmpty()) return emptyList()
        fun score(song: Song) = EngineSupport.evidenceScore(
            title, artist, durationSec, album,
            song.title, song.artist, song.durationSec, song.album,
        )
        val sorted = candidates.sortedByDescending { score(it) }
        val passed = sorted.filter { score(it) >= 2 }
        return passed.ifEmpty { sorted.take(1) }
    }

    private suspend fun searchByEapi(keyword: String): List<Song> {
        val root = eapiRequest(
            "/eapi/search/song/list/page",
            JSONObject()
                .put("limit", "30")
                .put("offset", "0")
                .put("keyword", keyword)
                .put("scene", "NORMAL")
                .put("needCorrect", "true"),
        )
        val resources = root.optJSONObject("data")?.optJSONArray("resources")
            ?: return emptyList()
        val songs = mutableListOf<Song>()
        for (i in 0 until resources.length()) {
            val simple = resources.optJSONObject(i)
                ?.optJSONObject("baseInfo")?.optJSONObject("simpleSongData") ?: continue
            mapSong(simple)?.let { songs.add(it) }
        }
        return songs
    }

    private suspend fun searchByCloudSearch(keyword: String): List<Song> {
        val form = "s=${EngineSupport.encode(keyword)}&type=1&offset=0&limit=30"
        val text = EngineSupport.postText(
            client, "https://music.163.com/api/cloudsearch/pc", form,
        ) ?: return emptyList()
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
        val songsJson = root.optJSONObject("result")?.optJSONArray("songs")
            ?: return emptyList()
        val songs = mutableListOf<Song>()
        for (i in 0 until songsJson.length()) {
            val song = songsJson.optJSONObject(i) ?: continue
            mapSong(song)?.let { songs.add(it) }
        }
        return songs
    }

    private fun mapSong(song: JSONObject): Song? {
        if (!song.has("id")) return null
        val artists = song.optJSONArray("artists") ?: song.optJSONArray("ar")
        val artistNames = mutableListOf<String>()
        if (artists != null) {
            for (i in 0 until artists.length()) {
                artists.optJSONObject(i)?.optString("name", "")
                    ?.takeIf { it.isNotEmpty() }?.let { artistNames.add(it) }
            }
        }
        val albumObj = song.optJSONObject("album") ?: song.optJSONObject("al")
        val durationMs = song.optLong("duration", song.optLong("dt", 0L))
        return Song(
            id = song.optLong("id", -1L).takeIf { it >= 0 } ?: return null,
            title = song.optString("name", ""),
            artist = artistNames.joinToString("/"),
            album = albumObj?.optString("name", "")?.ifBlank { null },
            durationSec = (durationMs / 1000L).toInt(),
        )
    }

    private suspend fun fetchLyrics(song: Song): String? {
        val root = runCatching {
            eapiRequest(
                "/eapi/song/lyric/v1",
                JSONObject()
                    .put("id", song.id)
                    .put("lv", "-1")
                    .put("tv", "-1")
                    .put("rv", "-1")
                    .put("yv", "-1"),
            )
        }.getOrNull() ?: return null
        val yrc = optLyric(root, "yrc")
        val lrc = optLyric(root, "lrc")
        return parseOriginalLyrics(yrc, lrc)
    }

    private fun optLyric(root: JSONObject, key: String): String =
        root.optJSONObject(key)?.optString("lyric", "").orEmpty()

    // -- EAPI session -------------------------------------------------------

    private suspend fun ensureInit() {
        if (initialized) return
        initMutex.withLock {
            if (initialized) return
            resetPreCookies()
            try {
                val root = registerAnonimous(
                    JSONObject().put("username", anonimousUsername()).put("e_r", true)
                )
                if (root.opt("code").toString() != "200") {
                    throw IllegalStateException("NetEase anonymous login failed")
                }
                if (!cookieJar.containsKey("WNMCID")) {
                    cookieJar["WNMCID"] =
                        randomChars(6, "abcdefghijklmnopqrstuvwxyz") + "." + System.currentTimeMillis() + ".01.0"
                }
                initialized = true
            } catch (e: Exception) {
                // Pre-cookies remain set; requests may still succeed.
            }
        }
    }

    private fun resetPreCookies() {
        cookieJar.clear()
        cookieJar["os"] = "pc"
        cookieJar["deviceId"] = deviceId
        cookieJar["osver"] = osver
        cookieJar["clientSign"] = clientSign
        cookieJar["channel"] = "netease"
        cookieJar["mode"] = mode
        cookieJar["appver"] = APP_VER
    }

    private fun cookieHeader(): String =
        cookieJar.entries.joinToString("; ") { "${it.key}=${it.value}" }

    private suspend fun eapiRequest(path: String, params: JSONObject): JSONObject {
        try {
            ensureInit()
        } catch (e: Exception) {
            if (cookieJar.isEmpty()) resetPreCookies()
        }
        val body = "params=" + buildEapiParams(path, params)
        val decrypted = postEapi(path, body) ?: return JSONObject()
        val root = runCatching { JSONObject(decrypted) }.getOrNull() ?: return JSONObject()
        val code = root.opt("code").toString()
        if (code == "301" || code == "401") {
            synchronized(cookieJar) {
                cookieJar.clear()
                initialized = false
            }
            throw java.io.IOException("NetEase session invalid")
        }
        return root
    }

    private suspend fun registerAnonimous(params: JSONObject): JSONObject {
        val body = "params=" + buildEapiParams(REGISTER_PATH, params)
        val decrypted = postEapi(REGISTER_PATH, body) ?: return JSONObject()
        return runCatching { JSONObject(decrypted) }.getOrNull() ?: JSONObject()
    }

    /** POSTs an EAPI form body, captures cookies, returns decrypted JSON text. */
    private suspend fun postEapi(path: String, body: String): String? {
        val response = client.post("https://interface.music.163.com$path") {
            header("Referer", "https://music.163.com/")
            header("User-Agent", USER_AGENT)
            header("Accept", "*/*")
            header("Host", "interface.music.163.com")
            val cookie = cookieHeader()
            if (cookie.isNotEmpty()) header("Cookie", cookie)
            contentType(ContentType.Application.FormUrlEncoded)
            setBody(body)
        }
        if (response.status.value != 200) return null
        captureCookies(response.headers.getAll("Set-Cookie").orEmpty())
        val raw = response.bodyAsBytes()
        return aesDecrypt(raw)
    }

    private fun captureCookies(setCookies: List<String>) {
        for (line in setCookies) {
            val pair = line.split(";", limit = 2)[0]
            val index = pair.indexOf('=')
            if (index <= 0) continue
            val key = pair.substring(0, index).trim()
            val value = pair.substring(index + 1).trim()
            if (key.isNotEmpty() && value.isNotEmpty()) cookieJar[key] = value
        }
    }

    private fun buildEapiParams(path: String, params: JSONObject): String {
        val header = JSONObject()
            .put("clientSign", clientSign)
            .put("osver", osver)
            .put("deviceId", deviceId)
            .put("os", "pc")
            .put("appver", APP_VER)
            .put("requestId", System.currentTimeMillis().toString())
        params.put("header", header.toString())
        if (!params.has("e_r")) params.put("e_r", true)
        val actualPath = path.replace("/eapi/", "/api/")
        val paramsText = params.toString()
        val digest = md5Hex("nobody" + actualPath + "use" + paramsText + "md5forencrypt")
        val data = "$actualPath-36cd479b6b5-$paramsText-36cd479b6b5-$digest"
        return aesEncryptHex(data)
    }

    private fun anonimousUsername(): String {
        val xored = StringBuilder(deviceId.length)
        for (i in deviceId.indices) {
            val left = deviceId[i]
            val right = DEVICEID_XOR_KEY[i % DEVICEID_XOR_KEY.length]
            xored.append((left.code xor right.code).toChar())
        }
        val md5 = MessageDigest.getInstance("MD5").digest(xored.toString().toByteArray(Charsets.UTF_8))
        val combined = deviceId + " " + Base64.getEncoder().encodeToString(md5)
        return Base64.getEncoder().encodeToString(combined.toByteArray(Charsets.UTF_8))
    }

    private fun randomChars(length: Int, alphabet: String): String =
        buildString(length) { repeat(length) { append(alphabet[Random.nextInt(alphabet.length)]) } }

    private fun randomMac(): String =
        (1..6).joinToString(":") { "%02X".format(Random.nextInt(256)) }

    private fun generateClientSign(): String =
        randomMac() + "@@@" + randomChars(8, "ABCDEFGHIJKLMNOPQRSTUVWXYZ") + "@@@@@@" +
            randomChars(64, "0123456789abcdef")

    // -- Crypto (AES-128-ECB/PKCS5 with the public desktop app key) ----------

    private fun md5Hex(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun aesEncryptHex(data: String): String {
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(EAPI_KEY.toByteArray(Charsets.UTF_8), "AES"))
        val encrypted = cipher.doFinal(data.toByteArray(Charsets.UTF_8))
        return encrypted.joinToString("") { "%02x".format(it) }
    }

    private fun aesDecrypt(raw: ByteArray): String? = runCatching {
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(EAPI_KEY.toByteArray(Charsets.UTF_8), "AES"))
        cipher.doFinal(raw).toString(Charsets.UTF_8)
    }.getOrNull()

    // -- Lyrics parsing ------------------------------------------------------

    private fun parseOriginalLyrics(yrc: String, lrc: String): String? {
        if (yrc.isNotBlank()) {
            parseYrc(yrc)?.let { return it }
        }
        if (lrc.isBlank()) return null
        if (Regex("^\\s*\\{\"").containsMatchIn(lrc)) {
            return parseMixedLrc(lrc)
        }
        val filtered = lrc.lineSequence()
            .filterNot { it.trimStart().startsWith("{") }
            .joinToString("\n")
            .trim()
        return filtered.takeIf { it.isNotEmpty() }
    }

    /**
     * YRC (`[start,duration](wordStart,wordDuration,flag)word...`) to
     * rich-sync LRC. Segments after the last timed word fold into that
     * word's text; whitespace-only segments become a trailing space.
     */
    private fun parseYrc(text: String): String? {
        val lineRegex = Regex("^\\[(\\d+),(\\d+)](.*)$")
        val wordRegex = Regex("\\((\\d+),(\\d+),\\d+\\)([^()]*)")
        val out = mutableListOf<String>()
        for (rawLine in text.split(Regex("\\r?\\n"))) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("{")) continue
            val lineMatch = lineRegex.matchEntire(line) ?: continue
            val lineStart = lineMatch.groupValues[1].toLongOrNull() ?: continue
            val content = lineMatch.groupValues[3]

            val matches = wordRegex.findAll(content).toList()
            if (matches.isEmpty()) {
                if (content.isNotBlank()) out.add(EngineSupport.lrcTimestamp(lineStart) + content.trim())
                continue
            }
            val words = mutableListOf<Pair<Long, String>>()
            val prefix = content.substring(0, matches.first().range.first)
            if (prefix.isNotBlank()) words.add(lineStart to prefix)
            for ((index, match) in matches.withIndex()) {
                val segmentStart = match.groups[3]!!.range.first
                val segmentEnd = if (index < matches.size - 1) {
                    matches[index + 1].range.first
                } else {
                    content.length
                }
                val segment = content.substring(segmentStart, segmentEnd)
                val trimmed = segment.trim()
                if (trimmed.isEmpty()) continue
                val wordStart = match.groupValues[1].toLongOrNull() ?: continue
                val rendered = trimmed + if (segment.lastOrNull()?.isWhitespace() == true) " " else ""
                words.add(wordStart to rendered)
            }
            if (words.isEmpty()) continue
            val fullText = words.joinToString("") { it.second }.trim()
            if (fullText.isEmpty()) continue
            val head = EngineSupport.lrcTimestamp(words.first().first)
            val body = words.joinToString("") { (start, wordText) ->
                "<${EngineSupport.lrcTimestamp(start).removeSurrounding("[", "]")}>$wordText"
            }
            out.add(head + body)
        }
        return out.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    /** Mixed format: JSON credit/timed lines (`{"t":ms,"c":[{"tx":".."}]}`) interleaved with LRC. */
    private fun parseMixedLrc(text: String): String? {
        data class Item(val start: Long, val text: String)
        val items = mutableListOf<Item>()
        val timeRegex = Regex("\\[(\\d+):(\\d{2})(?:[.:](\\d{1,3}))?]")
        fun parseTimeMs(min: String, sec: String, frac: String?): Long {
            val fracText = (frac ?: "0").padEnd(3, '0').take(3)
            return (min.toLong() * 60 + sec.toLong()) * 1000 + fracText.toLong()
        }
        for (rawLine in text.split(Regex("\\r?\\n"))) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("{")) {
                val obj = runCatching { JSONObject(line) }.getOrNull() ?: continue
                val start = obj.optLong("t", 0L)
                val parts = obj.optJSONArray("c") ?: continue
                val builder = StringBuilder()
                for (i in 0 until parts.length()) {
                    val tx = parts.optJSONObject(i)?.optString("tx", "").orEmpty()
                    if (tx.isNotEmpty()) builder.append(tx)
                }
                val value = builder.toString().trim()
                if (value.isNotEmpty()) items.add(Item(start, value))
                continue
            }
            val matches = timeRegex.findAll(line).toList()
            if (matches.isEmpty()) continue
            val content = line.substring(matches.last().range.last + 1).trim()
            if (content.isEmpty()) continue
            for (match in matches) {
                val start = parseTimeMs(
                    match.groupValues[1], match.groupValues[2], match.groupValues[3],
                )
                items.add(Item(start, content))
            }
        }
        if (items.isEmpty()) return null
        return items.sortedBy { it.start }
            .joinToString("\n") { EngineSupport.lrcTimestamp(it.start) + it.text }
    }
}
