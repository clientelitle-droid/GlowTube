package io.github.clientelitle.glowplayer.data.local

import kotlinx.coroutines.glowplayer.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What Deep GlowPlayer and paused watch history allow to be recorded. Writers ask here instead of reading
 * the preferences themselves, so every one of them follows the same rules.
 */
@Singleton
class PrivacyGate internal constructor(
    private val deepGlowPlayerActive: suspend () -> Boolean,
    private val watchHistoryPaused: suspend () -> Boolean,
    private val scrobbleDuringDeepGlowPlayer: suspend () -> Boolean,
) {
    @Inject
    constructor(preferences: PlayerPreferences) : this(
        deepGlowPlayerActive = preferences::isDeepGlowPlayerCurrentlyActive,
        watchHistoryPaused = { preferences.watchHistoryPaused.first() },
        scrobbleDuringDeepGlowPlayer = { preferences.deepGlowPlayerScrobble.first() },
    )

    /** Deep GlowPlayer is on and its timer has not run out. */
    suspend fun isDeepGlowPlayerActive(): Boolean = deepGlowPlayerActive()

    suspend fun isWatchHistoryPaused(): Boolean = watchHistoryPaused()

    /** Listens go to scrobbling services unless Deep GlowPlayer is on and the user kept them private. */
    suspend fun allowsScrobbling(): Boolean = !deepGlowPlayerActive() || scrobbleDuringDeepGlowPlayer()

    /**
     * Songs go into the recently played list that music recommendations read only while Deep GlowPlayer is
     * off and watch history runs. "Save to watch history" in Deep GlowPlayer keeps history without teaching
     * recommendations, so it does not open this list.
     */
    suspend fun allowsListeningHistory(): Boolean = !deepGlowPlayerActive() && !watchHistoryPaused()

    /** Searches stay out of history during Deep GlowPlayer, whatever the watch history switch says. */
    suspend fun allowsSearchHistory(): Boolean = !deepGlowPlayerActive()
}
