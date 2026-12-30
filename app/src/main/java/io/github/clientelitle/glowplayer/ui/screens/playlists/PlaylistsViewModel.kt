package io.github.clientelitle.glowplayer.ui.screens.playlists

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.account.AccountLibrary
import io.github.clientelitle.glowplayer.data.account.AccountLibraryPlaylist
import io.github.clientelitle.glowplayer.data.account.AccountPlaylists
import io.github.clientelitle.glowplayer.data.account.PlaylistPrivacy
import io.github.clientelitle.glowplayer.data.account.moveFromGlowPlayer
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.local.PlaylistRepository
import io.github.clientelitle.glowplayer.data.model.PlaylistInfo
import io.github.clientelitle.glowplayer.data.playlist.PlaylistCardColour
import io.github.clientelitle.glowplayer.data.playlist.PlaylistImport
import io.github.clientelitle.glowplayer.data.playlist.PlaylistListOrder
import io.github.clientelitle.glowplayer.data.playlist.PlaylistTransfer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.flowOf
import kotlinx.coroutines.glowplayer.receiveAsGlowPlayer
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.glowplayer.update
import kotlinx.coroutines.launch
import java.util.Optional
import javax.inject.Inject

@HiltViewModel
class PlaylistsViewModel
    @Inject
    constructor(
        private val repository: PlaylistRepository,
        private val transfer: PlaylistTransfer,
        private val preferences: PlayerPreferences,
        private val merger: PlaylistMerger,
        accountLibrary: Optional<AccountLibrary> = Optional.empty(),
        accountPlaylists: Optional<AccountPlaylists> = Optional.empty(),
    ) : ViewModel() {
        private val account = accountLibrary.orElse(null)
        private val accountEdits = accountPlaylists.orElse(null)

        private val _uiState = MutableStateGlowPlayer(PlaylistsUiState(isLoading = true))
        val uiState: StateGlowPlayer<PlaylistsUiState> = _uiState.asStateGlowPlayer()

        private val _messages = Channel<PlaylistUiMessage>(Channel.BUFFERED)
        val messages: GlowPlayer<PlaylistUiMessage> = _messages.receiveAsGlowPlayer()

        private val sharing = SharingStarted.WhileSubscribed(5_000)

        val listOrder: StateGlowPlayer<PlaylistListOrder> =
            preferences.playlistListOrder.stateIn(viewModelScope, sharing, PlaylistListOrder.NEWEST)

        val videoCompactLayout: StateGlowPlayer<Boolean> = preferences.playlistsCompactLayout.stateIn(viewModelScope, sharing, false)
        val musicCompactLayout: StateGlowPlayer<Boolean> =
            preferences.musicPlaylistsCompactLayout.stateIn(viewModelScope, sharing, false)
        val compactCards: StateGlowPlayer<Boolean> = preferences.playlistsCompactCards.stateIn(viewModelScope, sharing, false)
        val cardColour: StateGlowPlayer<PlaylistCardColour> =
            preferences.playlistCardColour.stateIn(viewModelScope, sharing, PlaylistCardColour.ARTWORK)

        /** The account's YouTube playlists, listed with GlowPlayer's own; empty without an account. */
        val accountVideoPlaylists: StateGlowPlayer<List<AccountLibraryPlaylist>> = accountPlaylists(music = false)

        val accountMusicPlaylists: StateGlowPlayer<List<AccountLibraryPlaylist>> = accountPlaylists(music = true)

        private fun accountPlaylists(music: Boolean): StateGlowPlayer<List<AccountLibraryPlaylist>> =
            (account?.playlists(music) ?: flowOf(emptyList())).stateIn(viewModelScope, sharing, emptyList())

        /** Null until read, so the page never flashes Videos before switching to a remembered Music. */
        val showMusic: StateGlowPlayer<Boolean?> = preferences.playlistsShowMusic.stateIn(viewModelScope, sharing, null)

        init {
            observePlaylists()
        }

        private fun observePlaylists() {
            viewModelScope.launch {
                launch {
                    repository.getUserCreatedVideoPlaylistsGlowPlayer().collect { playlists ->
                        _uiState.update { it.copy(isLoading = false, playlists = playlists) }
                    }
                }
                launch {
                    repository.getSavedVideoPlaylistsGlowPlayer().collect { savedPlaylists ->
                        _uiState.update { it.copy(savedPlaylists = savedPlaylists) }
                    }
                }
            }
        }

        fun createPlaylist(
            name: String,
            description: String,
        ) {
            viewModelScope.launch {
                repository.createPlaylist(
                    playlistId = System.currentTimeMillis().toString(),
                    name = name,
                    description = description,
                    isPrivate = true,
                )
            }
        }

        fun mergePlaylists(request: PlaylistMergeRequest) {
            viewModelScope.launch { _messages.send(merger.merge(request)) }
        }

        /** Imports the playlist files or zips at [sources]; the result says what to tell the viewer and where to go. */
        suspend fun importPlaylists(
            sources: List<Uri>,
            fallbackName: String,
        ): PlaylistImport = transfer.importAll(sources, fallbackName)

        /** Saves every playlist into [target] as one zip; null when it could not be written, else how many it holds. */
        suspend fun exportAll(target: Uri): Int? = transfer.writeLibraryTo(target)

        fun setListOrder(order: PlaylistListOrder) {
            viewModelScope.launch { preferences.setPlaylistListOrder(order) }
        }

        /** Music and video playlists each keep their own list or grid choice (#2769). */
        fun setCompactLayout(
            music: Boolean,
            compact: Boolean,
        ) {
            viewModelScope.launch {
                if (music) preferences.setMusicPlaylistsCompactLayout(compact) else preferences.setPlaylistsCompactLayout(compact)
            }
        }

        fun setShowMusic(showMusic: Boolean) {
            viewModelScope.launch { preferences.setPlaylistsShowMusic(showMusic) }
        }

        fun reorderPlaylists(orderedIds: List<String>) {
            viewModelScope.launch { repository.reorderPlaylists(orderedIds) }
        }

        /** Whether a new playlist goes to a signed-in account, where the viewer can choose who sees it. */
        val createsOnAccount: StateGlowPlayer<Boolean> =
            (accountEdits?.isSignedIn ?: flowOf(false)).stateIn(viewModelScope, sharing, false)

        /** Makes the playlist on the account when there is one; [inGlowPlayer] makes it in GlowPlayer without one, or if YouTube refused. */
        fun createOnAccount(
            name: String,
            description: String,
            music: Boolean,
            privacy: PlaylistPrivacy = PlaylistPrivacy.PRIVATE,
            inGlowPlayer: () -> Unit,
        ) {
            val account = accountEdits ?: return inGlowPlayer()
            viewModelScope.launch { if (account.create(name, description, music, emptyList(), privacy) == null) inGlowPlayer() }
        }

        /** Moves GlowPlayer's [playlist] to the account, as [moveFromGlowPlayer] does. */
        fun moveToAccount(
            playlist: PlaylistInfo,
            music: Boolean,
            onDone: (moved: Boolean) -> Unit,
        ) {
            val account = accountEdits ?: return
            viewModelScope.launch { onDone(account.moveFromGlowPlayer(repository, playlist, music)) }
        }

        /** Deletes the account's own playlist on YouTube, or takes one it saved out of its library. */
        fun removeFromAccount(
            playlistId: String,
            own: Boolean,
        ) {
            val account = accountEdits ?: return
            viewModelScope.launch { if (own) account.delete(playlistId) else account.setInLibrary(playlistId, saved = false) }
        }

        fun renameOnAccount(
            playlistId: String,
            name: String,
        ) {
            val account = accountEdits ?: return
            viewModelScope.launch { account.edit(playlistId, name, description = null) }
        }

        fun deletePlaylist(playlistId: String) {
            viewModelScope.launch {
                repository.deletePlaylist(playlistId)
            }
        }
    }

data class PlaylistsUiState(
    val isLoading: Boolean = false,
    val playlists: List<PlaylistInfo> = emptyList(),
    val savedPlaylists: List<PlaylistInfo> = emptyList(),
)
