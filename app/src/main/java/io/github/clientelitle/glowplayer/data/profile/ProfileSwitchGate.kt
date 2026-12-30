package io.github.clientelitle.glowplayer.data.profile

import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer

/**
 * Closed while this process switches profile. Until it exits, nothing from outside the app (the system media
 * controls, a car, a widget) may start or browse the old profile's music. It only reopens if the switch fails.
 */
object ProfileSwitchGate {
    private val switching = MutableStateGlowPlayer<String?>(null)

    /** The profile being switched to while the gate is closed, for the screen that covers the app meanwhile. */
    val target: StateGlowPlayer<String?> = switching.asStateGlowPlayer()

    val isSwitching: Boolean get() = switching.value != null

    internal fun close(target: String) {
        switching.value = target
    }

    internal fun reopen() {
        switching.value = null
    }
}
