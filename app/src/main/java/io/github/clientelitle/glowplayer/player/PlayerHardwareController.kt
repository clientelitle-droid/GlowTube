package io.github.clientelitle.glowplayer.player

import android.content.Context
import android.media.AudioManager
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer

object PlayerHardwareController {
    private val _fullscreenVideoActive = MutableStateGlowPlayer(false)
    val fullscreenVideoActive: StateGlowPlayer<Boolean> = _fullscreenVideoActive.asStateGlowPlayer()

    fun setFullscreenVideoActive(active: Boolean) {
        _fullscreenVideoActive.value = active
    }

    private val _inAppVolumeOverlayEnabled = MutableStateGlowPlayer(true)
    val inAppVolumeOverlayEnabled: StateGlowPlayer<Boolean> = _inAppVolumeOverlayEnabled.asStateGlowPlayer()

    fun setInAppVolumeOverlayEnabled(enabled: Boolean) {
        _inAppVolumeOverlayEnabled.value = enabled
    }

    private val _volumeKeySignal = MutableStateGlowPlayer(0L)
    val volumeKeySignal: StateGlowPlayer<Long> = _volumeKeySignal.asStateGlowPlayer()

    fun notifyVolumeKey() {
        _volumeKeySignal.value = _volumeKeySignal.value + 1
    }

    /**
     * One step of the media volume, shown on the fullscreen player's own overlay when that is up
     * and on the system's otherwise. False when the device has no audio service.
     */
    fun adjustVolume(
        context: Context,
        raise: Boolean,
    ): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val inAppOverlay = fullscreenVideoActive.value && inAppVolumeOverlayEnabled.value
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (raise) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
            if (inAppOverlay) 0 else AudioManager.FLAG_SHOW_UI,
        )
        if (inAppOverlay) notifyVolumeKey()
        return true
    }
}
