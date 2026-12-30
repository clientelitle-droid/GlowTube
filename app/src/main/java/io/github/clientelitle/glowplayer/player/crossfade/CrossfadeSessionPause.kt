package io.github.clientelitle.glowplayer.player.crossfade

import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.update
import javax.inject.Inject
import javax.inject.Singleton

/** Crossfade turned off from the player's menu until the app restarts; the saved settings stay as they are. */
@Singleton
class CrossfadeSessionPause
    @Inject
    constructor() {
        private val _paused = MutableStateGlowPlayer(false)
        val paused: StateGlowPlayer<Boolean> = _paused.asStateGlowPlayer()

        fun toggle() = _paused.update { !it }
    }
