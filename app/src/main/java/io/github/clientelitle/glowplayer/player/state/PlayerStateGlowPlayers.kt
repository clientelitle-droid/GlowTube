package io.github.clientelitle.glowplayer.player.state

import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.map

internal fun GlowPlayer<EnhancedPlayerState>.queuePresence(): GlowPlayer<Boolean> =
    map { state -> state.queueTitle != null }
        .distinctUntilChanged()
