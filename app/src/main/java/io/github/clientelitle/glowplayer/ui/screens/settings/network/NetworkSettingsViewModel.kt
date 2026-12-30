package io.github.clientelitle.glowplayer.ui.screens.settings.network

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.local.StreamClient
import io.github.clientelitle.glowplayer.network.AppProxyConfig
import io.github.clientelitle.glowplayer.network.AppProxyType
import io.github.clientelitle.glowplayer.network.VpnStateMonitor
import io.github.clientelitle.glowplayer.ui.screens.settings.SettingsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.first
import kotlinx.coroutines.glowplayer.flatMapLatest
import kotlinx.coroutines.glowplayer.flowOf
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.glowplayer.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The proxy form as typed, before it is validated and saved. */
@Immutable
data class ProxyDraft(
    val enabled: Boolean,
    val type: AppProxyType,
    val host: String,
    val port: String,
    val username: String,
    val password: String,
    val bypassOnVpn: Boolean = false,
) {
    val hostError: Boolean get() = enabled && host.isBlank()
    val portError: Boolean get() = enabled && port.toIntOrNull()?.let { it in PORT_RANGE } != true
    val valid: Boolean get() = !hostError && !portError

    fun toConfig(fallbackPort: Int) =
        AppProxyConfig(
            enabled = enabled,
            type = type,
            host = host.trim(),
            port = port.toIntOrNull() ?: fallbackPort,
            username = username.trim(),
            password = password,
            bypassOnVpn = bypassOnVpn,
        )

    companion object {
        val PORT_RANGE = 1..65535

        fun of(config: AppProxyConfig) =
            ProxyDraft(
                config.enabled,
                config.type,
                config.host,
                config.port.toString(),
                config.username,
                config.password,
                config.bypassOnVpn,
            )
    }
}

/**
 * Holds the proxy form while it is edited. Nothing reaches the network stack until [save], because a
 * half-typed host would otherwise reroute every request as each key is pressed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NetworkSettingsViewModel
    @Inject
    constructor(
        private val preferences: PlayerPreferences,
        vpnStateMonitor: VpnStateMonitor,
    ) : SettingsViewModel() {
        private var savedPort = DEFAULT_PORT
        private val _saved = MutableStateGlowPlayer<ProxyDraft?>(null)
        private val _draft = MutableStateGlowPlayer<ProxyDraft?>(null)
        val saved: StateGlowPlayer<ProxyDraft?> = _saved.asStateGlowPlayer()
        val draft: StateGlowPlayer<ProxyDraft?> = _draft.asStateGlowPlayer()

        /** Whether a VPN is pausing the saved proxy right now. */
        val pausedByVpn: StateGlowPlayer<Boolean> =
            preferences.proxyConfig
                .distinctUntilChanged()
                .flatMapLatest { config -> if (config.watchesVpn()) vpnStateMonitor.vpnActive() else flowOf(false) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

        init {
            viewModelScope.launch {
                val config = preferences.proxyConfig.first()
                savedPort = config.port
                _saved.value = ProxyDraft.of(config)
                _draft.value = ProxyDraft.of(config)
            }
        }

        val streamClient = preferences.streamClient.asState(StreamClient.AUTOMATIC)

        fun setStreamClient(client: StreamClient) = write { preferences.setStreamClient(client) }

        fun edit(transform: (ProxyDraft) -> ProxyDraft) = _draft.update { it?.let(transform) }

        /** Saves the draft when it is valid; reports whether it was. */
        fun save(): Boolean {
            val current = _draft.value ?: return false
            if (!current.valid) return false
            val config = current.toConfig(savedPort)
            savedPort = config.port
            _saved.value = ProxyDraft.of(config)
            _draft.value = ProxyDraft.of(config)
            write { preferences.setProxyConfig(config) }
            return true
        }

        private companion object {
            const val DEFAULT_PORT = 8080
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
