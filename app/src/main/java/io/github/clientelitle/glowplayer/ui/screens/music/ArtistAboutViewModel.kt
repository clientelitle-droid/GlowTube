package io.github.clientelitle.glowplayer.ui.screens.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.music.similarity.ArtistFacts
import io.github.clientelitle.glowplayer.data.music.similarity.MusicSimilarity
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Open-data facts for the artist page's About section, fetched once per artist when About first shows. */
@HiltViewModel
class ArtistAboutViewModel
    @Inject
    constructor(
        private val similarity: MusicSimilarity,
    ) : ViewModel() {
        private val _facts = MutableStateGlowPlayer<ArtistFacts?>(null)
        val facts: StateGlowPlayer<ArtistFacts?> = _facts.asStateGlowPlayer()
        private var requested: String? = null

        fun load(artistName: String) {
            if (artistName.isBlank() || requested == artistName) return
            requested = artistName
            _facts.value = null
            viewModelScope.launch { _facts.value = runCatching { similarity.artistFacts(artistName) }.getOrNull() }
        }
    }
