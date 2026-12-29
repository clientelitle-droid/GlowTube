package cl.glowtube

import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.VideoStream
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
        val muxed = info.videoStreams
            .filter { !it.isVideoOnly }
            .maxByOrNull { parseResolution(it.resolution) }
        if (muxed != null) {
            val mime = muxed.format?.mimeType
            return ResolvedYouTubeStream(muxed.content, mime, info.name)
        }

        val dash = info.dashMpdUrl
        if (!dash.isNullOrBlank()) {
            return ResolvedYouTubeStream(dash, MimeTypes.APPLICATION_MPD, info.name)
        }

        val hls = info.hlsUrl
        if (!hls.isNullOrBlank()) {
            return ResolvedYouTubeStream(hls, MimeTypes.APPLICATION_M3U8, info.name)
        }

        val audio = info.audioStreams.maxByOrNull { it.averageBitrate }
        if (audio != null) {
            return ResolvedYouTubeStream(audio.content, audio.format?.mimeType, info.name, true)
        }
        throw IllegalStateException("YouTube no entregó streams reproducibles para este vídeo.")
    }

    private fun parseResolution(value: String?): Int {
        if (value.isNullOrBlank()) return 0
        return Regex("\\d+").find(value)?.value?.toIntOrNull() ?: 0
    }
}
