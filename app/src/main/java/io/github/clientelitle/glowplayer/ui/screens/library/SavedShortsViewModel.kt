package io.github.clientelitle.glowplayer.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.local.SavedShorts
import io.github.clientelitle.glowplayer.data.model.Video
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.stateIn
import javax.inject.Inject

private const val SHARING_TIMEOUT_MS = 5_000L

@HiltViewModel
class SavedShortsViewModel
    @Inject
    constructor(
        private val saved: SavedShorts,
    ) : ViewModel() {
        val savedShorts: StateGlowPlayer<List<Video>> =
            saved.videos
                .map { shorts -> shorts.filterNot { it.isMusic } }
                .distinctUntilChanged()
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(stopTimeoutMillis = SHARING_TIMEOUT_MS),
                    emptyList(),
                )

        fun loadMore() = saved.loadMore()
    }
