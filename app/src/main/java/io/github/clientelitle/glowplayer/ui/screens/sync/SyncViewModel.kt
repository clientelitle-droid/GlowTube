package io.github.clientelitle.glowplayer.ui.screens.sync

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.clientelitle.glowplayer.data.profile.ProfileRepository
import io.github.clientelitle.glowplayer.data.profile.SyncProfile
import io.github.clientelitle.glowplayer.sync.SyncManager
import io.github.clientelitle.glowplayer.sync.SyncState
import io.github.clientelitle.glowplayer.sync.protocol.SyncRole
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.stateIn
import javax.inject.Inject

/** Thin ViewModel over the singleton [SyncManager] (which survives config changes). */
@HiltViewModel
class SyncViewModel
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val manager: SyncManager,
        profiles: ProfileRepository,
    ) : ViewModel() {
        val state: StateGlowPlayer<SyncState> = manager.state

        val syncsHere: Boolean = SyncProfile.syncsHere(context)

        val syncProfileName: StateGlowPlayer<String> =
            profiles.state
                .map { SyncProfile.name(it, context) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

        fun host(
            role: SyncRole,
            collections: List<String>,
        ) = manager.host(role, collections)

        fun join(
            role: SyncRole,
            qrText: String,
            collections: List<String>,
        ) = manager.join(role, qrText, collections)

        fun extendPairingForManualShare(): String? = manager.extendPairingForManualShare()

        fun confirmSas(matches: Boolean) = manager.confirmSas(matches)

        fun confirmConsent(accepted: Boolean) = manager.confirmConsent(accepted)

        fun cancel() = manager.cancel()

        fun reset() = manager.reset()
    }
