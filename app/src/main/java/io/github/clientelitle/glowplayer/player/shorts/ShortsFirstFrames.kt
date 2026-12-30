package io.github.clientelitle.glowplayer.player.shorts

import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.update

/**
 * The reels whose slot has drawn a frame on a surface. A page drops its poster on that frame rather
 * than on "playing" or "buffering", which can flip before anything is on screen or after it already is.
 */
internal class ShortsFirstFrames {
    private val rendered = MutableStateGlowPlayer<Set<String>>(emptySet())
    val renderedVideoIds: StateGlowPlayer<Set<String>> = rendered.asStateGlowPlayer()

    fun onRendered(videoId: String?) {
        videoId ?: return
        rendered.update { it + videoId }
    }

    fun forget(videoId: String?) {
        videoId ?: return
        rendered.update { it - videoId }
    }

    fun clear() {
        rendered.value = emptySet()
    }
}
