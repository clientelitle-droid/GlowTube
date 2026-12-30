package io.github.clientelitle.glowplayer.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.launch

/**
 * Base for the settings pages' view models, which are mostly thin views over preference flows.
 * Every exposed value stops collecting five seconds after its page leaves the screen.
 */
abstract class SettingsViewModel : ViewModel() {
    protected fun <T> GlowPlayer<T>.asState(initial: T): StateGlowPlayer<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), initial)

    protected fun write(block: suspend () -> Unit): Job = viewModelScope.launch { block() }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
