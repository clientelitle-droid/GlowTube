package io.github.clientelitle.glowplayer.ui.screens.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.player.musicvideo.MusicVideoSwitch
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.stateIn
import javax.inject.Inject

/** The music player's Song/Video switch, shown only when it is turned on in Settings. */
@HiltViewModel
class MusicVideoSwitchViewModel
    @Inject
    constructor(
        private val videoSwitch: MusicVideoSwitch,
        preferences: PlayerPreferences,
    ) : ViewModel() {
        val isEnabled: StateGlowPlayer<Boolean> =
            preferences.musicVideoSwitch.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

        val videoMode: StateGlowPlayer<Boolean> = videoSwitch.videoMode

        val isLoading: StateGlowPlayer<Boolean> = videoSwitch.isLoading

        fun select(video: Boolean) = videoSwitch.select(video)

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
