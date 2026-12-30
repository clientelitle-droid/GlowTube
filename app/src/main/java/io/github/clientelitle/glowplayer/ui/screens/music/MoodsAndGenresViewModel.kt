package io.github.clientelitle.glowplayer.ui.screens.music

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.clientelitle.glowplayer.innertube.YouTube
import io.github.clientelitle.glowplayer.innertube.pages.MoodAndGenres
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MoodsAndGenresViewModel @Inject constructor() : ViewModel() {
    
    private val _moodAndGenres = MutableStateGlowPlayer<List<MoodAndGenres>?>(null)
    val moodAndGenres: StateGlowPlayer<List<MoodAndGenres>?> = _moodAndGenres.asStateGlowPlayer()
    
    private val _isLoading = MutableStateGlowPlayer(true)
    val isLoading: StateGlowPlayer<Boolean> = _isLoading.asStateGlowPlayer()
    
    private val _error = MutableStateGlowPlayer<String?>(null)
    val error: StateGlowPlayer<String?> = _error.asStateGlowPlayer()
    
    init {
        loadMoodAndGenres()
    }
    
    private fun loadMoodAndGenres() {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            try {
                YouTube.moodAndGenres()
                    .onSuccess { result ->
                        Log.d("MoodsGenresVM", "Loaded ${result.size} mood/genre categories")
                        _moodAndGenres.value = result
                        _isLoading.value = false
                    }
                    .onFailure { exception ->
                        Log.e("MoodsGenresVM", "Failed to load moods and genres", exception)
                        _error.value = exception.message ?: "Failed to load moods & genres"
                        _isLoading.value = false
                    }
            } catch (e: Exception) {
                Log.e("MoodsGenresVM", "Exception loading moods and genres", e)
                _error.value = e.message ?: "An error occurred"
                _isLoading.value = false
            }
        }
    }
    
    fun retry() {
        loadMoodAndGenres()
    }
}
