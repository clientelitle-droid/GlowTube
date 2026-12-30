package io.github.clientelitle.glowplayer.ui.screens.settings.taste

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.recommendation.music.FavouriteArtistCatalog
import io.github.clientelitle.glowplayer.data.recommendation.music.FavouriteArtistPicker
import io.github.clientelitle.glowplayer.data.recommendation.music.FavouriteArtistsStore
import javax.inject.Inject

@HiltViewModel
internal class FavouriteArtistsViewModel
    @Inject
    constructor(
        store: FavouriteArtistsStore,
        catalog: FavouriteArtistCatalog,
    ) : ViewModel() {
        val picker = FavouriteArtistPicker(viewModelScope, store, catalog)
    }
