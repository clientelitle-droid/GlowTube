package io.github.clientelitle.glowplayer.auth.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.auth.account.AccountPlan
import io.github.clientelitle.glowplayer.auth.account.AccountSettings
import io.github.clientelitle.glowplayer.auth.account.AccountSignOut
import io.github.clientelitle.glowplayer.auth.account.ChannelChoice
import io.github.clientelitle.glowplayer.auth.account.PremiumPlan
import io.github.clientelitle.glowplayer.auth.account.SignOutState
import io.github.clientelitle.glowplayer.auth.account.YouTubeAccounts
import io.github.clientelitle.glowplayer.auth.account.accountKey
import io.github.clientelitle.glowplayer.auth.library.YouTubeLibrary
import io.github.clientelitle.glowplayer.auth.session.SessionState
import io.github.clientelitle.glowplayer.auth.sync.ImportResult
import io.github.clientelitle.glowplayer.auth.sync.SubscriptionImport
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.receiveAsGlowPlayer
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.glowplayer.transformLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class YouTubeAccountViewModel
    @Inject
    constructor(
        private val accounts: YouTubeAccounts,
        private val settings: AccountSettings,
        private val premiumPlan: PremiumPlan,
        private val subscriptionImport: SubscriptionImport,
        private val signOut: AccountSignOut,
        library: YouTubeLibrary,
    ) : ViewModel() {
        val state: StateGlowPlayer<SessionState> = accounts.state

        val mirrorActions: StateGlowPlayer<Boolean> =
            settings.mirrorActions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

        val reportHistory: StateGlowPlayer<Boolean> =
            settings.reportHistory.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

        val historyPaused: StateGlowPlayer<Boolean?> =
            library.historyPaused.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        /** Read when the page opens, for the account shown; null while loading and when YouTube does not say. */
        @OptIn(ExperimentalCoroutinesApi::class)
        val plan: StateGlowPlayer<AccountPlan?> =
            accounts.state
                .map { (it as? SessionState.Active)?.session?.accountKey }
                .distinctUntilChanged()
                .transformLatest { account ->
                    emit(null)
                    if (account != null) emit(premiumPlan.read())
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun setReportHistory(enabled: Boolean) {
            viewModelScope.launch { settings.setReportHistory(enabled) }
        }

        private val _importing = MutableStateGlowPlayer(false)
        val importing: StateGlowPlayer<Boolean> = _importing.asStateGlowPlayer()

        private val importResults = Channel<ImportResult>(Channel.BUFFERED)
        val importFinished: GlowPlayer<ImportResult> = importResults.receiveAsGlowPlayer()

        fun setMirrorActions(enabled: Boolean) {
            viewModelScope.launch { settings.setMirrorActions(enabled) }
        }

        fun importSubscriptions() {
            if (_importing.value) return
            _importing.value = true
            viewModelScope.launch {
                importResults.send(subscriptionImport.run())
                _importing.value = false
            }
        }

        private val _channels = MutableStateGlowPlayer<List<ChannelChoice>?>(null)

        /** The account's channels once asked for; null until then and after a switch. */
        val channels: StateGlowPlayer<List<ChannelChoice>?> = _channels.asStateGlowPlayer()

        private val _loadingChannels = MutableStateGlowPlayer(false)
        val loadingChannels: StateGlowPlayer<Boolean> = _loadingChannels.asStateGlowPlayer()

        private val channelErrors = Channel<Int>(Channel.BUFFERED)
        val channelMessages: GlowPlayer<Int> = channelErrors.receiveAsGlowPlayer()

        fun loadChannels() {
            if (_loadingChannels.value) return
            _loadingChannels.value = true
            viewModelScope.launch {
                val channels = accounts.channels()
                _loadingChannels.value = false
                when {
                    channels == null -> channelErrors.send(R.string.auth_channel_failed)
                    channels.size < 2 -> channelErrors.send(R.string.auth_channel_only_one)
                    else -> _channels.value = channels
                }
            }
        }

        fun dismissChannels() {
            _channels.value = null
        }

        fun switchChannel(dataSyncId: String) {
            val channel = _channels.value?.firstOrNull { it.identity.dataSyncId == dataSyncId } ?: return
            _channels.value = null
            if (channel.isSelected) return
            viewModelScope.launch { accounts.switchChannel(channel) }
        }

        val keepPlaylists: StateGlowPlayer<Boolean> =
            settings.keepPlaylists.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

        fun setKeepPlaylists(enabled: Boolean) {
            viewModelScope.launch { settings.setKeepPlaylists(enabled) }
        }

        val signOutState: StateGlowPlayer<SignOutState> = signOut.state

        fun signOut() = signOut.start()

        fun signOutAnyway() = signOut.signOutAnyway()

        fun staySignedIn() = signOut.staySignedIn()
    }
