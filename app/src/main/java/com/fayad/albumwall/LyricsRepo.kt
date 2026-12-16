package com.fayad.albumwall

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class LyricLine(val original: String, val translated: String?)

/**
 * Lyrics come from LRCLIB (free, no key). Translation uses Google's public web
 * translation endpoint, so it needs internet and may be rate limited.
 */
object LyricsRepo {
    private val cache = HashMap<String, String>()
    private const val UA = "AlbumWall/1.0 (Android)"

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun http(url: String, body: String? = null): String? {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8000
            c.readTimeout = 10000
            c.setRequestProperty("User-Agent", UA)
            if (body != null) {
                c.requestMethod = "POST"
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            if (c.responseCode !in 200..299) return null
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    suspend fun lyrics(t: Track): String? = withContext(Dispatchers.IO) {
        val hit = synchronized(cache) { cache[t.key] }
        if (hit != null) return@withContext hit
        val found = try { find(t) } catch (e: Exception) { null }
        if (found != null) synchronized(cache) { cache[t.key] = found }
        found
    }

    private fun find(t: Track): String? {
        val q = StringBuilder("track_name=${enc(t.title)}&artist_name=${enc(t.artist)}")
        if (t.album.isNotBlank()) q.append("&album_name=${enc(t.album)}")
        if (t.durationMs > 0) q.append("&duration=${t.durationMs / 1000}")
        val direct = http("https://lrclib.net/api/get?$q")
        if (direct != null) {
            val s = pick(JSONObject(direct))
            if (s != null) return s
        }
        val firstArtist = t.artist.split(",", "&", ";").first().trim()
        val search = http("https://lrclib.net/api/search?q=${enc(firstArtist + " " + clean(t.title))}") ?: return null
        val arr = JSONArray(search)
        for (i in 0 until arr.length()) {
            val s = pick(arr.getJSONObject(i))
            if (s != null) return s
        }
        return null
    }

    private fun pick(o: JSONObject): String? {
        if (!o.isNull("plainLyrics")) {
            val p = o.getString("plainLyrics")
            if (p.isNotBlank()) return p
        }
        if (!o.isNull("syncedLyrics")) {
            val s = o.getString("syncedLyrics")
            if (s.isNotBlank()) {
                val ts = Regex("^\\[[^\\]]*]\\s*")
                return s.lines().joinToString("\n") { it.replace(ts, "") }
            }
        }
        return null
    }

    private fun clean(title: String): String =
        title.replace(Regex("\\s*[(\\[][^)\\]]*[)\\]]"), "")
            .replace(Regex("\\s+-\\s+.*$"), "")
            .trim()

    /** Returns one entry per input line (null when a line could not be translated). */
    suspend fun translate(lines: List<String>, to: String): List<String?> = withContext(Dispatchers.IO) {
        val out = arrayOfNulls<String>(lines.size)
        val idx = lines.indices.filter { lines[it].isNotBlank() }
        for (chunk in idx.chunked(25)) {
            val joined = chunk.joinToString("\n") { lines[it].replace("\n", " ") }
            val parts = gtx(joined, to)?.split("\n")
            if (parts != null && parts.size == chunk.size) {
                chunk.forEachIndexed { k, i -> out[i] = parts[k].trim() }
            } else {
                for (i in chunk) out[i] = gtx(lines[i], to)?.trim()
            }
        }
        out.toList()
    }

    private fun gtx(text: String, to: String): String? {
        return try {
            val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=${enc(to)}&dt=t"
            val r = http(url, "q=" + enc(text)) ?: return null
            val arr = JSONArray(r).getJSONArray(0)
            val sb = StringBuilder()
            for (i in 0 until arr.length()) {
                val seg = arr.optJSONArray(i) ?: continue
                if (!seg.isNull(0)) sb.append(seg.getString(0))
            }
            sb.toString()
        } catch (e: Exception) {
            null
        }
    }
}
