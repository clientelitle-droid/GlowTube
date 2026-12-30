package io.github.clientelitle.glowplayer.ui.components.music.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.innertube.YouTube
import io.github.clientelitle.glowplayer.innertube.pages.SongCredit
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerEmptyState
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerErrorState
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerLoadingIndicator
import io.github.clientelitle.glowplayer.ui.components.shared.quickactions.MediaDetailRows
import io.github.clientelitle.glowplayer.utils.PerformanceDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal sealed interface SongCreditsState {
    data object Loading : SongCreditsState

    data object Failed : SongCreditsState

    data class Loaded(
        val credits: List<SongCredit>,
    ) : SongCreditsState
}

/** Loads a song's credits once and keeps them, so reopening the page asks nothing again. */
@HiltViewModel
internal class SongCreditsViewModel
    @Inject
    constructor() : ViewModel() {
        private val cache = HashMap<String, SongCreditsState.Loaded>()
        private val _state = MutableStateGlowPlayer<SongCreditsState>(SongCreditsState.Loading)
        val state: StateGlowPlayer<SongCreditsState> = _state.asStateGlowPlayer()
        private var loadJob: Job? = null

        fun load(videoId: String) {
            loadJob?.cancel()
            val kept = cache[videoId]
            _state.value = kept ?: SongCreditsState.Loading
            if (kept != null) return
            loadJob =
                viewModelScope.launch {
                    val credits = withContext(PerformanceDispatcher.networkIO) { YouTube.songCredits(videoId).getOrNull() }
                    ensureActive()
                    _state.value =
                        credits?.let(SongCreditsState::Loaded)?.also { cache[videoId] = it }
                            ?: SongCreditsState.Failed
                }
        }
    }

/** A song's performers, writers and producers, each a row that copies its names. */
@Composable
internal fun SongCreditsPage(
    videoId: String,
    viewModel: SongCreditsViewModel = hiltViewModel(),
) {
    LaunchedEffect(videoId) { viewModel.load(videoId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        SongCreditsState.Loading -> {
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                GlowPlayerLoadingIndicator()
            }
        }

        SongCreditsState.Failed -> {
            GlowPlayerErrorState(error = stringResource(R.string.song_credits_failed), onRetry = { viewModel.load(videoId) })
        }

        is SongCreditsState.Loaded -> {
            if (current.credits.isEmpty()) {
                GlowPlayerEmptyState(title = stringResource(R.string.song_credits_empty), icon = Icons.Outlined.Groups)
            } else {
                MediaDetailRows(details = current.credits.map { it.role to it.names.joinToString() })
            }
        }
    }
}
