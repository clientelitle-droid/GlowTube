package io.github.clientelitle.glowplayer.ui.tv

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.ui.components.layout.navigation.NavigationVisibility
import io.github.clientelitle.glowplayer.ui.tv.navigation.TvNavigation
import io.github.clientelitle.glowplayer.ui.tv.navigation.tvNavigation
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.stateIn
import javax.inject.Inject

/** The TV shell's tabs, read from the same navigation settings the phone's bar uses. */
@HiltViewModel
class TvShellViewModel
    @Inject
    constructor(
        preferences: PlayerPreferences,
    ) : ViewModel() {
        val navigation: StateGlowPlayer<TvNavigation?> =
            combine(
                preferences.navTabOrder,
                preferences.defaultNavTabIndex,
                preferences.homeNavigationEnabled,
                preferences.musicNavigationEnabled,
            ) { order, defaultTabId, home, music ->
                tvNavigation(order, defaultTabId, NavigationVisibility(home = home, music = music))
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    }
