package io.github.clientelitle.glowplayer.discord

import android.app.Activity
import kotlinx.coroutines.glowplayer.StateGlowPlayer

interface DiscordPresenceTransport {
    val isAvailable: Boolean
    val connectionState: StateGlowPlayer<DiscordConnectionState>
    val linkedAccountName: StateGlowPlayer<String?>
    val lastError: StateGlowPlayer<String?>

    fun attachActivity(activity: Activity?)

    suspend fun link(): DiscordLinkResult

    suspend fun connect(tokens: DiscordAuthTokens): DiscordLinkResult

    suspend fun update(payload: DiscordPresencePayload): Boolean

    suspend fun clear(): Boolean

    suspend fun disconnect(): Boolean

    suspend fun unlink(): Boolean

    fun close()

    /** [close], returning only once what it sends has left the app: the process may exit right after. */
    suspend fun closeBeforeExit() = close()
}
