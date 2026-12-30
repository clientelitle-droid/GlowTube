package io.github.clientelitle.glowplayer.service

import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import java.util.concurrent.atomic.AtomicInteger

/**
 * Whether the music service is alive in this process, for instance after the system media controls
 * resumed it. Kept apart from [Media3MusicService] so reading it never loads the service class.
 */
internal object MusicServiceState {
    private val state = MutableStateGlowPlayer(false)

    /** For waiting until the service has stopped, as a profile switch does. */
    val running: StateGlowPlayer<Boolean> = state.asStateGlowPlayer()

    private val cars = AtomicInteger()

    /** A car (Android Auto or Automotive) is connected to the music session. */
    val isCarConnected: Boolean get() = cars.get() > 0

    fun carConnected() {
        cars.incrementAndGet()
    }

    fun carDisconnected() {
        cars.updateAndGet { (it - 1).coerceAtLeast(0) }
    }

    var isRunning: Boolean
        get() = state.value
        set(value) {
            state.value = value
        }
}
