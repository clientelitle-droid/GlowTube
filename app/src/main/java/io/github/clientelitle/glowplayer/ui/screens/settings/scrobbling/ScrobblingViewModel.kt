package io.github.clientelitle.glowplayer.ui.screens.settings.scrobbling

import android.content.Context
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.data.scrobble.AudioscrobblerKeys
import io.github.clientelitle.glowplayer.data.scrobble.ScrobbleService
import io.github.clientelitle.glowplayer.data.scrobble.ScrobbleSettings
import io.github.clientelitle.glowplayer.data.scrobble.ScrobbleStore
import io.github.clientelitle.glowplayer.data.scrobble.ScrobbleWebhook
import io.github.clientelitle.glowplayer.data.scrobble.ScrobbleWorker
import io.github.clientelitle.glowplayer.data.scrobble.Scrobbler
import io.github.clientelitle.glowplayer.data.scrobble.TasteImport
import io.github.clientelitle.glowplayer.data.scrobble.lastFmRecentlyUnavailable
import io.github.clientelitle.glowplayer.ui.screens.settings.SettingsViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.receiveAsGlowPlayer
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

internal sealed interface SignInState {
    data object Idle : SignInState

    data object Working : SignInState

    data object Done : SignInState

    data class Failed(
        val message: String?,
    ) : SignInState
}

@HiltViewModel
internal class ScrobblingViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val store: ScrobbleStore,
        private val scrobbler: Scrobbler,
        private val tasteImport: TasteImport,
    ) : SettingsViewModel() {
        val settings = store.settings.asState(ScrobbleSettings())

        /** Last.fm sign-in needs a key: the build's, or the viewer's own once they turn it on. */
        val lastFmReady = store.settings.map { scrobbler.lastFmKeys(it) != null }.asState(false)

        /** Last.fm refused the key's reads with error 33 in the past day. */
        val lastFmDataUnavailable =
            store.settings
                .map { lastFmRecentlyUnavailable(it.lastFmUnavailableAtMs, System.currentTimeMillis()) }
                .asState(false)

        private val _signIn = MutableStateGlowPlayer<SignInState>(SignInState.Idle)
        val signIn: StateGlowPlayer<SignInState> = _signIn.asStateGlowPlayer()

        fun signIn(
            service: ScrobbleService,
            userName: String,
            passwordOrToken: String,
        ) {
            _signIn.value = SignInState.Working
            viewModelScope.launch {
                _signIn.value =
                    scrobbler
                        .signIn(service, userName, passwordOrToken)
                        .fold(onSuccess = { SignInState.Done }, onFailure = { SignInState.Failed(it.message) })
            }
        }

        private val _importing = MutableStateGlowPlayer<ScrobbleService?>(null)
        val importing: StateGlowPlayer<ScrobbleService?> = _importing.asStateGlowPlayer()

        private val _messages = Channel<String>(Channel.BUFFERED)

        /** Import results, for the page's snackbar. */
        val messages: GlowPlayer<String> = _messages.receiveAsGlowPlayer()

        fun importTaste(service: ScrobbleService) {
            if (_importing.value != null) return
            _importing.value = service
            viewModelScope.launch {
                val message =
                    tasteImport.importTopArtists(service).fold(
                        onSuccess = { added ->
                            if (added == 0) {
                                context.getString(R.string.scrobbling_import_none)
                            } else {
                                context.resources.getQuantityString(R.plurals.scrobbling_import_done, added, added)
                            }
                        },
                        onFailure = { context.getString(R.string.scrobbling_import_failed) },
                    )
                _importing.value = null
                _messages.send(message)
            }
        }

        fun resetSignIn() {
            _signIn.value = SignInState.Idle
        }

        fun signOut(service: ScrobbleService) = write { scrobbler.signOut(service) }

        /** A Last.fm session belongs to the key it was made with, so changing the key signs out. */
        fun setOwnKeys(
            enabled: Boolean,
            keys: AudioscrobblerKeys,
        ) = write {
            val before = store.current()
            store.setOwnKeys(enabled, keys)
            if (before.ownKeyEnabled != enabled || (enabled && before.ownKeys != keys)) scrobbler.signOut(ScrobbleService.LASTFM)
        }

        fun setNowPlaying(enabled: Boolean) = write { store.setNowPlaying(enabled) }

        fun setScrobbleLocal(enabled: Boolean) = write { store.setScrobbleLocal(enabled) }

        fun setSendLikes(enabled: Boolean) = write { store.setSendLikes(enabled) }

        fun setOpenMusicData(enabled: Boolean) = write { store.setOpenMusicData(enabled) }

        fun sendNow() = ScrobbleWorker.enqueue(context)

        fun saveWebhook(
            id: String?,
            name: String,
            url: String,
        ) = write { store.saveWebhook(ScrobbleWebhook(id ?: UUID.randomUUID().toString(), name.trim(), url.trim())) }

        fun removeWebhook(id: String) = write { store.removeWebhook(id) }
    }
