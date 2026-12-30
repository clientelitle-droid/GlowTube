package io.github.clientelitle.glowplayer.data.recommendation.music

import io.github.clientelitle.glowplayer.data.recommendation.MusicSection
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Daily Mixes the music home built last, so a mix page opens with the songs the home showed
 * without reading the home's state (which would keep the home loading behind the page).
 */
@Singleton
class DailyMixStore
    @Inject
    constructor() {
        private val _mixes = MutableStateGlowPlayer<List<MusicSection>>(emptyList())
        val mixes: StateGlowPlayer<List<MusicSection>> = _mixes.asStateGlowPlayer()

        fun publish(mixes: List<MusicSection>) {
            _mixes.value = mixes
        }
    }
