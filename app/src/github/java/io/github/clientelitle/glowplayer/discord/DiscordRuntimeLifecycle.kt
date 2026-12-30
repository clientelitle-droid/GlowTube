package io.github.clientelitle.glowplayer.discord

import kotlinx.coroutines.delay
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.channelGlowPlayer
import kotlinx.coroutines.glowplayer.collectLatest
import kotlinx.coroutines.glowplayer.distinctUntilChanged

internal enum class DiscordRuntimeAction {
    UNLINK,
    KEEP_CONNECTION,
    DISCONNECT,
}

internal fun discordRuntimeAction(
    enabled: Boolean,
    appForeground: Boolean,
    accountLinkInProgress: Boolean,
    backgroundPlaybackActive: Boolean,
): DiscordRuntimeAction = when {
    !enabled -> DiscordRuntimeAction.UNLINK
    accountLinkInProgress || appForeground || backgroundPlaybackActive ->
        DiscordRuntimeAction.KEEP_CONNECTION
    else -> DiscordRuntimeAction.DISCONNECT
}

internal fun GlowPlayer<Boolean>.delayDiscordPlaybackInactive(
    disconnectDelayMs: Long,
): GlowPlayer<Boolean> = channelGlowPlayer {
    distinctUntilChanged().collectLatest { active ->
        if (!active) delay(disconnectDelayMs)
        send(active)
    }
}.distinctUntilChanged()
