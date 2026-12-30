package io.github.clientelitle.glowplayer.ui.screens.music

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.player.crossfade.CrossfadeSessionPause
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.stateIn
import javax.inject.Inject

/** Backs the music player menu's "Pause crossfade" row, shown only while crossfade is on in settings. */
@HiltViewModel
class CrossfadePauseViewModel
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val pause: CrossfadeSessionPause,
    ) : ViewModel() {
        val crossfadeOn: StateGlowPlayer<Boolean> =
            PlayerPreferences(context).musicCrossfadeEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

        val paused: StateGlowPlayer<Boolean> = pause.paused

        fun toggle() = pause.toggle()
    }
