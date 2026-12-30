package io.github.clientelitle.glowplayer.ui.screens.player

import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.player.state.EnhancedPlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.launchIn
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.onEach

/** Applies the Live chat settings for as long as [scope] lives; background loading rests while the video is paused. */
internal fun LiveChatController.followSettings(
    preferences: PlayerPreferences,
    playerState: GlowPlayer<EnhancedPlayerState>,
    scope: CoroutineScope,
) {
    preferences.liveChatEnabled.onEach(::setEnabled).launchIn(scope)
    combine(preferences.liveChatInBackground, playerState.map { it.playWhenReady }) { wanted, playing -> wanted && playing }
        .distinctUntilChanged()
        .onEach(::setBackgroundLoading)
        .launchIn(scope)
}
