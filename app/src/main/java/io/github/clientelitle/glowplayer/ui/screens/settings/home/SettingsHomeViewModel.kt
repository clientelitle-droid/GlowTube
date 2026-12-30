package io.github.clientelitle.glowplayer.ui.screens.settings.home

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.clientelitle.glowplayer.BuildConfig
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.recommendation.GlowPlayerNeuroEngine
import io.github.clientelitle.glowplayer.data.recommendation.GlowPlayerPersona
import io.github.clientelitle.glowplayer.data.update.AppRelease
import io.github.clientelitle.glowplayer.data.update.UpdateRepository
import io.github.clientelitle.glowplayer.player.DeepGlowPlayerManager
import io.github.clientelitle.glowplayer.ui.components.shared.DeepGlowPlayerState
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.glowplayer.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The update check the settings list runs on request; github builds only. */
sealed interface UpdateCheckState {
    data object Idle : UpdateCheckState

    data object Checking : UpdateCheckState

    data object UpToDate : UpdateCheckState

    data object Failed : UpdateCheckState

    data class Available(
        val release: AppRelease,
    ) : UpdateCheckState
}

@HiltViewModel
class SettingsHomeViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val playerPreferences: PlayerPreferences,
        private val updates: UpdateRepository,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        /** The search text; kept here so it outlives the list pane while a result's page covers it. */
        var query by mutableStateOf(savedState.get<String>(KEY_QUERY).orEmpty())
            private set

        fun updateQuery(value: String) {
            query = value
            savedState[KEY_QUERY] = value
        }

        val deepGlowPlayer: StateGlowPlayer<DeepGlowPlayerState> =
            combine(
                playerPreferences.deepGlowPlayerActive,
                playerPreferences.deepGlowPlayerActivatedAt,
                playerPreferences.deepGlowPlayerExpireHours,
                playerPreferences.deepGlowPlayerSaveToHistory,
                playerPreferences.deepGlowPlayerScrobble,
            ) { active, activatedAt, expireHours, saveToHistory, scrobble ->
                DeepGlowPlayerState(active, activatedAt, expireHours, saveToHistory, scrobble)
            }.combine(playerPreferences.deepGlowPlayerOnSearch) { state, onSearch ->
                state.copy(showOnSearch = onSearch)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DeepGlowPlayerState())

        private val _persona = MutableStateGlowPlayer<GlowPlayerPersona?>(null)
        val persona: StateGlowPlayer<GlowPlayerPersona?> = _persona.asStateGlowPlayer()

        private val _updateCheck = MutableStateGlowPlayer<UpdateCheckState>(UpdateCheckState.Idle)
        val updateCheck: StateGlowPlayer<UpdateCheckState> = _updateCheck.asStateGlowPlayer()

        init {
            refreshPersona()
        }

        /** Re-reads the persona; the engine exposes no stream, so the list refreshes it when shown. */
        fun refreshPersona() {
            viewModelScope.launch {
                _persona.value = runCatching { GlowPlayerNeuroEngine.getPersona(GlowPlayerNeuroEngine.getBrainSnapshot()) }.getOrNull()
            }
        }

        fun setDeepGlowPlayerEnabled(enabled: Boolean) {
            viewModelScope.launch { DeepGlowPlayerManager.setEnabled(context, enabled) }
        }

        fun setDeepGlowPlayerExpireHours(hours: Int) {
            viewModelScope.launch { playerPreferences.setDeepGlowPlayerExpireHours(hours) }
        }

        fun setDeepGlowPlayerSaveToHistory(enabled: Boolean) {
            viewModelScope.launch { playerPreferences.setDeepGlowPlayerSaveToHistory(enabled) }
        }

        fun setDeepGlowPlayerScrobble(enabled: Boolean) {
            viewModelScope.launch { playerPreferences.setDeepGlowPlayerScrobble(enabled) }
        }

        fun setDeepGlowPlayerOnSearch(enabled: Boolean) {
            viewModelScope.launch { playerPreferences.setDeepGlowPlayerOnSearch(enabled) }
        }

        fun checkForUpdates() {
            if (!BuildConfig.UPDATER_ENABLED || _updateCheck.value == UpdateCheckState.Checking) return
            _updateCheck.value = UpdateCheckState.Checking
            viewModelScope.launch {
                val result =
                    runCatching { updates.fetch() }
                        .fold(
                            onSuccess = { info -> info?.let { UpdateCheckState.Available(it) } ?: UpdateCheckState.UpToDate },
                            onFailure = { UpdateCheckState.Failed },
                        )
                _updateCheck.value = result
            }
        }

        fun consumeUpdateCheck() {
            _updateCheck.update { if (it == UpdateCheckState.Checking) it else UpdateCheckState.Idle }
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
            const val KEY_QUERY = "settings_search_query"
        }
    }
