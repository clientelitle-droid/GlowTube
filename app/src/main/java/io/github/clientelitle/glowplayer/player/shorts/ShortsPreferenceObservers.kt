package io.github.clientelitle.glowplayer.player.shorts

import io.github.clientelitle.glowplayer.player.subtitle.SubtitleAutoPolicy
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.emptyGlowPlayer
import kotlinx.coroutines.launch

internal class ShortsPreferenceObservers(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    private var scope: CoroutineScope? = null

    val isRunning: Boolean
        get() = scope != null

    fun start(
        preferredAudioLanguage: GlowPlayer<String>,
        playbackMode: GlowPlayer<String>,
        playbackSpeed: GlowPlayer<Float>,
        onPreferredAudioLanguage: (String) -> Unit,
        onPlaybackMode: (String) -> Unit,
        onPlaybackSpeed: (Float) -> Unit,
        volumeNormalization: GlowPlayer<Boolean> = emptyGlowPlayer(),
        onVolumeNormalization: (Boolean) -> Unit = {},
        captionPolicy: GlowPlayer<SubtitleAutoPolicy> = emptyGlowPlayer(),
        onCaptionPolicy: (SubtitleAutoPolicy) -> Unit = {},
    ) {
        stop()
        val observerScope = CoroutineScope(SupervisorJob() + dispatcher)
        scope = observerScope
        observerScope.launch {
            preferredAudioLanguage.collect(onPreferredAudioLanguage)
        }
        observerScope.launch {
            playbackMode.collect(onPlaybackMode)
        }
        observerScope.launch {
            playbackSpeed.collect(onPlaybackSpeed)
        }
        observerScope.launch {
            volumeNormalization.collect(onVolumeNormalization)
        }
        observerScope.launch {
            captionPolicy.collect(onCaptionPolicy)
        }
    }

    fun stop() {
        scope?.cancel()
        scope = null
    }
}
