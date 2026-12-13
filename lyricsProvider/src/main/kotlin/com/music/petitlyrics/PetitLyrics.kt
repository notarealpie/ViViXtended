/**
 * vivimusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.music.petitlyrics

import com.music.lyricsprovider.EngineSupport
import com.music.lyricsprovider.model.ProviderCandidate
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Base64

/**
 * PetitLyrics (Japanese lyrics service). Queries the GetPetitLyricsData
 * API in tiers — word-synced (WSY XML), line-synced (LSY binary timings
 * zipped with the unsynced text), then unsynced text — and converts the
 * first tier that yields lyrics to LRC. Background-vocal bracket
 * splitting from the reference implementation is not reproduced; such
 * lines are kept inline.
 */
object PetitLyrics {

    private const val API_URL = "https://p0.petitlyrics.com/api/GetPetitLyricsData.php"
    private const val CLIENT_APP_ID = "p1110417"
    private const val TERMINAL_TYPE = "10"

    private const val TIER_UNSYNCED = 1
    private const val TIER_LINE_SYNC = 2
    private const val TIER_WORD_SYNC = 3

    private const val LSY_KEY_SWITCH_FLAG_OFF = 0x19
    private const val LSY_PROTECTION_ID_OFF = 0x1a
    private const val LSY_LINE_COUNT_OFF = 0x38
    private const val LSY_LINE_LENGTH_OFF = 0x42
    private const val LSY_PAYLOAD_START = 0xcc
    private const val LSY_MAX_LINES = 10_000
    private const val LSY_WRAP_CS = 65_536

    private val client by lazy { EngineSupport.httpClient() }
    private val throttle = EngineSupport.Throttle(500L)

    suspend fun getLyrics(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): Result<String> = runCatching {
        getCandidates(title, artist, durationSec, album).firstOrNull()?.lyrics
            ?: throw IllegalStateException("No PetitLyrics lyrics")
    }

    suspend fun getCandidates(
        title: String,
        artist: String,
        durationSec: Int,
        album: String?,
    ): List<ProviderCandidate> {
        if (title.isBlank() || artist.isBlank()) return emptyList()

        // Tier 1: word-synced payloads.
        val wordSongs = fetchSongs(title, artist, album, TIER_WORD_SYNC)
        for (song in wordSongs) {
            val payload = decodeBase64(song.lyricsData) ?: continue
            if (classify(payload) != TIER_WORD_SYNC) continue
            val rich = parseWsyRich(payload) ?: continue
            return listOf(candidateOf(song, rich))
        }

        // Tier 2: line-synced binary timings zipped with unsynced text.
        val lineSongs = fetchSongs(title, artist, album, TIER_LINE_SYNC)
        for (song in lineSongs) {
            val payload = decodeBase64(song.lyricsData) ?: continue
            if (classify(payload) != TIER_LINE_SYNC) continue
            val timings = decodeLsyTimings(payload)
            if (timings.isEmpty()) continue
            val text = fetchUnsyncedTextSameId(title, artist, album, song.lyricsId)
                ?: continue
            val lrc = zipLineSync(timings, text) ?: continue
            return listOf(candidateOf(song, lrc))
        }

        // Tier 3: unsynced text (LRC or plain).
        val plainSongs = fetchSongs(title, artist, album, TIER_UNSYNCED)
        for (song in plainSongs) {
            val payload = decodeBase64(song.lyricsData) ?: continue
            if (classify(payload) != TIER_UNSYNCED) continue
            val text = payload.toString(Charsets.UTF_8).trim()
            if (text.isNotEmpty()) return listOf(candidateOf(song, text))
        }
        return emptyList()
    }

    private fun candidateOf(song: Song, lyrics: String): ProviderCandidate =
        ProviderCandidate(
            lyrics = lyrics,
            sourceTitle = song.title,
            sourceArtist = song.artist,
            sourceDurationSec = (song.durationMs / 1000L).toInt(),
            sourceAlbum = song.album,
        )

    private data class Song(
        val lyricsId: String,
        val title: String,
        val artist: String,
        val album: String?,
        val durationMs: Long,
        val lyricsData: String,
    )

    private suspend fun fetchUnsyncedTextSameId(
        title: String,
        artist: String,
        album: String?,
        lyricsId: String,
    ): String? {
        val songs = fetchSongs(title, artist, album, TIER_UNSYNCED, gated = false)
        var match: Song? = songs.firstOrNull { it.lyricsId == lyricsId }
        if (match == null && songs.size == 1) match = songs.firstOrNull()
        if (match == null) return null
        val payload = decodeBase64(match.lyricsData) ?: return null
        if (classify(payload) != TIER_UNSYNCED) return null
        return payload.toString(Charsets.UTF_8).takeIf { it.isNotBlank() }
    }

    /**
     * Fetches and score-gates one tier. With [gated] = false the raw song
     * list is returned sorted by score (used for the same-id text lookup).
     */
    private suspend fun fetchSongs(
        title: String,
        artist: String,
        album: String?,
        lyricsType: Int,
        gated: Boolean = true,
    ): List<Song> {
        throttle.await()
        val form = "clientAppId=${EngineSupport.encode(CLIENT_APP_ID)}" +
            "&terminalType=${EngineSupport.encode(TERMINAL_TYPE)}" +
            "&lyricsType=$lyricsType" +
            "&key_title=${EngineSupport.encode(cleanTitle(title))}" +
            "&key_artist=${EngineSupport.encode(artist)}" +
            "&key_album=${EngineSupport.encode(album.orEmpty())}"
        val xml = EngineSupport.postText(
            client, API_URL, form,
            headers = mapOf("User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64)"),
        ) ?: return emptyList()
        val songs = parseResponse(xml) ?: return emptyList()
        fun score(song: Song): Int = EngineSupport.evidenceScore(
            title, artist, 0, album,
            song.title, song.artist, (song.durationMs / 1000L).toInt(), song.album,
        )
        val sorted = songs.sortedByDescending { score(it) }
        if (!gated) return songs
        val passed = sorted.filter { score(it) >= 2 }
        return if (passed.isNotEmpty()) passed else sorted.take(1)
    }

    // (4-arg calls use gated=true default above)

    private fun cleanTitle(raw: String): String {
        val separator = Regex("\\s*[—–／〜]\\s*|\\s+[-/~]\\s+")
        val parts = separator.split(raw.trim())
        if (parts.size < 2) return raw
        val cleaned = StringBuilder(parts[0].trim())
        for (part in parts.drop(1)) {
            val tail = part.trim()
            if (tail.isEmpty()) continue
            val bracketed = (tail.startsWith("(") && tail.endsWith(")")) ||
                (tail.startsWith("[") && tail.endsWith("]"))
            val pureAscii = tail.all { it.code in 0x20..0x7E }
            if (!bracketed && !pureAscii) cleaned.append(" - ").append(tail)
        }
        return cleaned.toString().trim().ifEmpty { raw }
    }

    private fun parseResponse(xml: String): List<Song>? {
        return try {
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(ByteArrayInputStream(xml.toByteArray(Charsets.UTF_8)), "UTF-8")
            var status: String? = null
            val songs = mutableListOf<Song>()
            var lyricsId = ""
            var title = ""
            var artist = ""
            var album: String? = null
            var durationMs = 0L
            var lyricsData = ""
            var hasLyricsData = false
            var field: String? = null
            val text = StringBuilder()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        field = parser.name
                        text.setLength(0)
                    }
                    XmlPullParser.TEXT -> text.append(parser.text.orEmpty())
                    XmlPullParser.END_TAG -> {
                        val tag = parser.name
                        val value = text.toString()
                        when (tag) {
                            "status" -> status = value
                            "lyricsId" -> lyricsId = value
                            "title" -> title = value
                            "artist" -> artist = value
                            "album" -> album = value.ifBlank { null }
                            "duration" -> durationMs = value.trim().toLongOrNull() ?: 0L
                            "lyricsData" -> {
                                lyricsData = value.trim()
                                hasLyricsData = lyricsData.isNotEmpty()
                            }
                            "song" -> {
                                if (hasLyricsData) {
                                    songs.add(Song(lyricsId, title, artist, album, durationMs, lyricsData))
                                }
                                lyricsId = ""
                                title = ""
                                artist = ""
                                album = null
                                durationMs = 0L
                                lyricsData = ""
                                hasLyricsData = false
                            }
                        }
                        field = null
                    }
                }
                event = parser.next()
            }
            if (status != "00000000") null else songs
        } catch (e: Exception) {
            null
        }
    }

    private fun decodeBase64(data: String): ByteArray? =
        runCatching { Base64.getMimeDecoder().decode(data) }.getOrNull()?.takeIf { it.isNotEmpty() }

    /** WSY payloads are XML rooted at `<wsy>`; LSY payloads are binary. */
    private fun classify(payload: ByteArray): Int {
        val root = xmlRootPrefix(payload)
        if (root.size >= 4 && root[0] == '<'.code.toByte() && root[1] == 'w'.code.toByte() &&
            root[2] == 's'.code.toByte() && root[3] == 'y'.code.toByte()
        ) {
            return TIER_WORD_SYNC
        }
        val hasNul = payload.any { it == 0.toByte() }
        val validUtf8 = try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(payload))
            true
        } catch (e: Exception) {
            false
        }
        return if (hasNul || !validUtf8) TIER_LINE_SYNC else TIER_UNSYNCED
    }

    private fun xmlRootPrefix(raw: ByteArray): ByteArray {
        var i = 0
        if (raw.size >= 3 && raw[0] == 0xEF.toByte() && raw[1] == 0xBB.toByte() && raw[2] == 0xBF.toByte()) {
            i = 3
        }
        fun indexOf(needle: ByteArray, from: Int): Int {
            outer@ for (j in from..raw.size - needle.size) {
                for (k in needle.indices) {
                    if (raw[j + k] != needle[k]) continue@outer
                }
                return j
            }
            return -1
        }
        while (i < raw.size) {
            val b = raw[i].toInt()
            if (b == ' '.code || b == '\t'.code || b == '\r'.code || b == '\n'.code) {
                i++
                continue
            }
            if (i + 1 < raw.size && raw[i] == '<'.code.toByte() && raw[i + 1] == '?'.code.toByte()) {
                val end = indexOf("?>".toByteArray(Charsets.US_ASCII), i)
                if (end < 0) break
                i = end + 2
                continue
            }
            if (i + 3 < raw.size && raw[i] == '<'.code.toByte() && raw[i + 1] == '!'.code.toByte() &&
                raw[i + 2] == '-'.code.toByte() && raw[i + 3] == '-'.code.toByte()
            ) {
                val end = indexOf("-->".toByteArray(Charsets.US_ASCII), i)
                if (end < 0) break
                i = end + 3
                continue
            }
            break
        }
        return raw.copyOfRange(i, raw.size)
    }

    /**
     * Parses WSY word-sync XML (`<line><linestring>..</linestring><word>
     * <wordstring>w</wordstring><starttime>ms</starttime><endtime>ms</endtime>
     * </word>..</line>`) into rich-sync LRC. Whitespace-only tokens become a
     * trailing space on the previous word.
     */
    private fun parseWsyRich(payload: ByteArray): String? {
        return try {
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(ByteArrayInputStream(payload), "UTF-8")
            data class Token(val text: String, val start: Long, val end: Long)
            val lines = mutableListOf<String>()
            var tokens = mutableListOf<Token>()
            var inLine = false
            var inWord = false
            var tag: String? = null
            val wordText = StringBuilder()
            var wordStart = 0L
            var wordEnd = 0L
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        tag = parser.name
                        if (tag == "line") {
                            inLine = true
                            tokens = mutableListOf()
                        } else if (inLine && tag == "word") {
                            inWord = true
                            wordText.setLength(0)
                            wordStart = 0L
                            wordEnd = 0L
                        }
                    }
                    XmlPullParser.TEXT -> {
                        val textValue = parser.text.orEmpty()
                        if (inWord) {
                            when (tag) {
                                "wordstring" -> wordText.append(textValue)
                                "starttime" -> wordStart = textValue.trim().toLongOrNull() ?: 0L
                                "endtime" -> wordEnd = textValue.trim().toLongOrNull() ?: 0L
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val endTag = parser.name
                        if (inWord && endTag == "word") {
                            inWord = false
                            val textValue = wordText.toString()
                            if (textValue.isNotEmpty()) {
                                val start = wordStart.coerceAtLeast(0L)
                                tokens.add(Token(textValue, start, maxOf(start, wordEnd)))
                            }
                        } else if (inLine && endTag == "line") {
                            inLine = false
                            if (tokens.isNotEmpty()) {
                                val words = mutableListOf<Pair<Long, String>>()
                                for (token in tokens) {
                                    if (token.text.all { it.isWhitespace() || it == '\u2005' || it == '\u3000' || it == '\u00A0' }) {
                                        if (words.isNotEmpty()) {
                                            val prev = words.removeAt(words.lastIndex)
                                            words.add(prev.first to (prev.second + " "))
                                        }
                                        continue
                                    }
                                    words.add(token.start to token.text)
                                }
                                if (words.isNotEmpty()) {
                                    val head = EngineSupport.lrcTimestamp(words.first().first)
                                    val body = words.joinToString("") { (start, text) ->
                                        "<${EngineSupport.lrcTimestamp(start).removeSurrounding("[", "]")}>$text"
                                    }
                                    lines.add(head + body)
                                }
                            }
                            tokens = mutableListOf()
                        }
                        tag = null
                    }
                }
                event = parser.next()
            }
            lines.takeIf { it.isNotEmpty() }?.joinToString("\n")
        } catch (e: Exception) {
            null
        }
    }

    private fun deriveLsyKey(protectionId: Int, switchFlag: Boolean): Int {
        if (!switchFlag) return protectionId
        return (protectionId and 0x0003) or
            ((protectionId and 0x000c) shl 2) or
            ((protectionId and 0x0030) ushr 2) or
            ((protectionId and 0x00c0) shl 2) or
            ((protectionId and 0x0300) ushr 2) or
            ((protectionId and 0x0c00) shl 2) or
            ((protectionId and 0x3000) ushr 2) or
            (protectionId and 0xc000)
    }

    /** Decodes LSY line timings (centiseconds, XOR-obfuscated, wrap-unwrapped). */
    private fun decodeLsyTimings(raw: ByteArray): List<Long> {
        if (raw.size < LSY_PAYLOAD_START) return emptyList()
        val buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
        val lineCount = buf.getInt(LSY_LINE_COUNT_OFF)
        if (lineCount <= 0 || lineCount > LSY_MAX_LINES) return emptyList()
        val end = LSY_PAYLOAD_START + 2 * lineCount
        if (raw.size < end) return emptyList()
        val lineLength = buf.getShort(LSY_LINE_LENGTH_OFF).toInt() and 0xFFFF
        if (lineLength > 0 && raw.size != LSY_PAYLOAD_START + 2 * lineCount + lineLength * lineCount) {
            return emptyList()
        }
        val switchFlag = raw[LSY_KEY_SWITCH_FLAG_OFF] != 0.toByte()
        val protectionId = buf.getShort(LSY_PROTECTION_ID_OFF).toInt() and 0xFFFF
        val key = deriveLsyKey(protectionId, switchFlag)
        val out = mutableListOf<Long>()
        var wraps = 0L
        var prev = 0
        for (i in 0 until lineCount) {
            val cs = (buf.getShort(LSY_PAYLOAD_START + 2 * i).toInt() and 0xFFFF) xor key
            if (i > 0 && cs < prev) wraps++
            prev = cs
            out.add(cs + wraps * LSY_WRAP_CS)
        }
        return out
    }

    private fun zipLineSync(timingsCs: List<Long>, text: String): String? {
        var rows = text.replace("\r\n", "\n").split("\n")
        while (rows.isNotEmpty() && rows.last().isBlank()) rows = rows.dropLast(1)
        if (rows.size != timingsCs.size) return null
        val lines = mutableListOf<String>()
        for (i in rows.indices) {
            val row = rows[i]
                .replace('\u2005', ' ')
                .replace('\u3000', ' ')
                .replace('\u00A0', ' ')
                .trim()
            if (row.isEmpty()) continue
            val startMs = timingsCs[i] * 10L
            lines.add(EngineSupport.lrcTimestamp(startMs) + row)
        }
        return lines.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }
}
