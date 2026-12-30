package io.github.clientelitle.glowplayer.data.shorts

import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.first
import kotlinx.coroutines.glowplayer.flowOf
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShortsContentFilter(
    val enabled: GlowPlayer<Boolean>,
    /** The search Shorts chip stays while [enabled] is off. */
    val keptInSearch: GlowPlayer<Boolean> = flowOf(false),
) {
    @Inject
    constructor(preferences: PlayerPreferences) : this(
        preferences.shortsContentEnabled.distinctUntilChanged(),
        preferences.searchShortsWhenHidden.distinctUntilChanged(),
    )

    suspend fun isEnabled(): Boolean = enabled.first()
}
