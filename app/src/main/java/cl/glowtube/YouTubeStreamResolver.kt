package cl.glowtube

import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.stream.StreamInfo
import androidx.media3.common.MimeTypes

data class ResolvedYouTubeStream(
    val url: String,
    val mimeType: String?,
    val title: String,
    val audioOnly: Boolean = false
)

object YouTubeStreamResolver {
    @Volatile private var initialized = false

    @Synchronized
    private fun initialize() {
        if (initialized) return
        NewPipe.init(GlowTubeDownloader())
        initialized = true
    }

    fun resolve(watchUrl: String): ResolvedYouTubeStream {
        initialize()
        val info = StreamInfo.getInfo(watchUrl)

        // A NewPipe Stream's content is not always a URL. Never hand manifest
        // text or other inline content to ExoPlayer as if it were a network URL.
        val progressive = info.videoStreams
            .filter { !it.isVideoOnly() && it.isUrl }
            .sortedByDescending { parseResolution(it.resolution) }

        progressive.firstOrNull()?.let { stream ->
            val url = stream.content
            if (url.startsWith("https://") || url.startsWith("http://")) {
                return ResolvedYouTubeStream(url, stream.format?.mimeType, info.name)
            }
        }

        // DASH is preferred when YouTube only exposes adaptive video/audio tracks.
        val dash = info.dashMpdUrl
        if (!dash.isNullOrBlank() && (dash.startsWith("https://") || dash.startsWith("http://"))) {
            return ResolvedYouTubeStream(dash, MimeTypes.APPLICATION_MPD, info.name)
        }

        val hls = info.hlsUrl
        if (!hls.isNullOrBlank() && (hls.startsWith("https://") || hls.startsWith("http://"))) {
            return ResolvedYouTubeStream(hls, MimeTypes.APPLICATION_M3U8, info.name)
        }

        val audio = info.audioStreams
            .filter { it.isUrl && (it.content.startsWith("https://") || it.content.startsWith("http://")) }
            .maxByOrNull { it.averageBitrate }
        if (audio != null) {
            return ResolvedYouTubeStream(audio.content, audio.format?.mimeType, info.name, true)
        }

        val detail = info.errors.joinToString("; ") { it.message ?: it.javaClass.simpleName }
            .take(350)
        throw IllegalStateException(
            if (detail.isBlank()) "YouTube no entregó una URL de vídeo válida (puede requerir PoToken o bloquear este cliente)."
            else "No se pudo obtener un stream válido: $detail"
        )
    }

    private fun parseResolution(value: String?): Int {
        if (value.isNullOrBlank()) return 0
        return Regex("\\d+").find(value)?.value?.toIntOrNull() ?: 0
    }
}
