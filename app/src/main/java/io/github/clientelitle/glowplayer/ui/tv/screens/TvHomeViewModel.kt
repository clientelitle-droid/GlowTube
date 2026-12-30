package io.github.clientelitle.glowplayer.ui.tv.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.stateIn
import javax.inject.Inject

/** The two Home settings TV Home honours; the feed itself comes from the shared HomeViewModel. */
@HiltViewModel
class TvHomeViewModel
    @Inject
    constructor(
        preferences: PlayerPreferences,
    ) : ViewModel() {
        val feedEnabled: StateGlowPlayer<Boolean> =
            preferences.homeFeedEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
        val refreshOnReselect: StateGlowPlayer<Boolean> =
            preferences.refreshHomeOnReselect.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    }
