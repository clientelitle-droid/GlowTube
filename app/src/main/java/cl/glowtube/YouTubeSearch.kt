package cl.glowtube

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class YouTubeSearchItem(
    val videoId: String,
    val title: String,
    val channel: String,
    val duration: String,
    val thumbnail: String
) {
    val watchUrl: String get() = "https://www.youtube.com/watch?v=$videoId"
}

object YouTubeSearch {
    fun search(query: String): List<YouTubeSearchItem> {
        val connection = (URL("https://www.youtube.com/youtubei/v1/search").openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 12000
            connection.readTimeout = 18000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0")
            connection.setRequestProperty("X-YouTube-Client-Name", "1")
            connection.setRequestProperty("X-YouTube-Client-Version", CLIENT_VERSION)
            connection.setRequestProperty("Origin", "https://www.youtube.com")
            connection.setRequestProperty("Referer", "https://www.youtube.com/")
            val body = JSONObject()
                .put("context", JSONObject().put("client", JSONObject()
                    .put("clientName", "WEB")
                    .put("clientVersion", CLIENT_VERSION)
                    .put("hl", "es")
                    .put("gl", "CL")
                    .put("utcOffsetMinutes", -180)
                    .put("timeZone", "America/Santiago")))
                .put("query", query)
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            if (code !in 200..299) throw IllegalStateException("YouTube respondió HTTP $code")
            val root = JSONObject(response)
            val found = LinkedHashMap<String, YouTubeSearchItem>()
            collectVideoRenderers(root, found)
            return found.values.toList().take(30)
        } finally {
            connection.disconnect()
        }
    }

    private fun collectVideoRenderers(value: Any?, out: MutableMap<String, YouTubeSearchItem>) {
        when (value) {
            is JSONObject -> {
                val renderer = value.optJSONObject("videoRenderer")
                if (renderer != null) parseRenderer(renderer)?.let { if (!out.containsKey(it.videoId)) out[it.videoId] = it }
                val keys = value.keys()
                while (keys.hasNext()) collectVideoRenderers(value.opt(keys.next()), out)
            }
            is JSONArray -> for (i in 0 until value.length()) collectVideoRenderers(value.opt(i), out)
        }
    }

    private fun parseRenderer(r: JSONObject): YouTubeSearchItem? {
        val id = r.optString("videoId").takeIf { it.isNotBlank() } ?: return null
        val title = textValue(r.optJSONObject("title")).ifBlank { "Vídeo de YouTube" }
        val channel = textValue(r.optJSONObject("ownerText"))
            .ifBlank { textValue(r.optJSONObject("longBylineText")) }
        val duration = textValue(r.optJSONObject("lengthText"))
        val thumbs = r.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        var thumbnail = ""
        if (thumbs != null && thumbs.length() > 0) {
            thumbnail = thumbs.optJSONObject(thumbs.length() - 1)?.optString("url").orEmpty()
        }
        return YouTubeSearchItem(id, title, channel, duration, thumbnail)
    }

    private fun textValue(value: JSONObject?): String {
        if (value == null) return ""
        value.optString("simpleText").takeIf { it.isNotBlank() }?.let { return it }
        val runs = value.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
        }
    }

    private const val CLIENT_VERSION = "2.20261123.08.00"
}
