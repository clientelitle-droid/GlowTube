package io.github.clientelitle.glowplayer.ui.screens.music

import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.innertube.pages.RadioFilter
import io.github.clientelitle.glowplayer.player.EnhancedMusicPlayerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.update
import kotlinx.coroutines.launch

/**
 * The queue sheet's endless-radio switch. It shows on for the saved setting or for a station the
 * user started by name, so one tap stops whichever is running; turning it off ends that station too.
 */
internal class MusicRadioSwitch(
    private val scope: CoroutineScope,
    private val uiState: MutableStateGlowPlayer<MusicPlayerUiState>,
    private val playerPreferences: PlayerPreferences,
    private val stationActive: StateGlowPlayer<Boolean> = EnhancedMusicPlayerManager.radioStationActive,
    private val filters: StateGlowPlayer<List<RadioFilter>> = EnhancedMusicPlayerManager.radioTuning.filters,
    private val endStation: () -> Unit = { EnhancedMusicPlayerManager.setRadioStationActive(false) },
) {
    fun observe() {
        scope.launch {
            combine(playerPreferences.musicEndlessRadioEnabled, stationActive) { enabled, station -> enabled || station }
                .collect { on -> uiState.update { it.copy(endlessRadioEnabled = on) } }
        }
        scope.launch { filters.collect { offered -> uiState.update { it.copy(radioFilters = offered) } } }
    }

    fun set(enabled: Boolean) {
        if (!enabled) endStation()
        scope.launch { playerPreferences.setMusicEndlessRadioEnabled(enabled) }
    }
}
