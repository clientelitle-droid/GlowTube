package io.github.clientelitle.glowplayer.ui.screens.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.account.AccountPlaylists
import io.github.clientelitle.glowplayer.data.account.AccountSaveChoices
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.local.PlaylistRepository
import io.github.clientelitle.glowplayer.data.model.PlaylistInfo
import io.github.clientelitle.glowplayer.data.music.model.MusicTrack
import io.github.clientelitle.glowplayer.data.music.model.toPlaylistVideo
import io.github.clientelitle.glowplayer.data.playlist.inListOrder
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.glowplayer.update
import kotlinx.coroutines.launch
import java.util.Optional
import java.util.UUID
import javax.inject.Inject

private const val SHARING_TIMEOUT_MS = 5_000L

/** Which of your own music playlists hold one song, and adding it to or removing it from them. */
@HiltViewModel
class SaveSongViewModel
    @Inject
    constructor(
        private val repository: PlaylistRepository,
        playerPreferences: PlayerPreferences,
        accountPlaylists: Optional<AccountPlaylists> = Optional.empty(),
    ) : ViewModel() {
        /** The account's YouTube playlists for the song, listed with GlowPlayer's own; empty without an account. */
        val account = AccountSaveChoices(accountPlaylists.orElse(null), viewModelScope, music = true)

        val playlists: StateGlowPlayer<List<PlaylistInfo>> =
            repository
                .getUserCreatedMusicPlaylistsGlowPlayer()
                .inListOrder(playerPreferences.playlistListOrder)
                .distinctUntilChanged()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SHARING_TIMEOUT_MS), emptyList())

        private val _savedIds = MutableStateGlowPlayer<Set<String>>(emptySet())
        val savedIds: StateGlowPlayer<Set<String>> = _savedIds.asStateGlowPlayer()

        private val membershipLoaded = MutableStateGlowPlayer(false)

        fun loadMembership(videoId: String) {
            account.load(videoId)
            membershipLoaded.value = false
            _savedIds.value = emptySet()
            viewModelScope.launch {
                _savedIds.value = repository.getPlaylistIdsForVideo(videoId).toSet()
                membershipLoaded.value = true
            }
        }

        fun toggle(
            track: MusicTrack,
            playlistId: String,
        ) {
            if (account.has(playlistId)) {
                account.set(track.videoId, playlistId, saved = !account.isSaved(playlistId))
                return
            }
            if (!membershipLoaded.value) return
            val wasSaved = playlistId in _savedIds.value
            _savedIds.update { if (wasSaved) it - playlistId else it + playlistId }
            viewModelScope.launch {
                runCatching {
                    if (wasSaved) {
                        repository.removeVideoFromPlaylist(playlistId, track.videoId)
                    } else {
                        repository.addVideoToPlaylist(playlistId, track.toPlaylistVideo(System.currentTimeMillis()))
                    }
                }.onFailure {
                    _savedIds.update { ids -> if (wasSaved) ids + playlistId else ids - playlistId }
                }
            }
        }

        /** Lists the account's playlists for saving [tracks] together. */
        fun startSavingSeveral(tracks: List<MusicTrack>) = account.loadForSeveral(tracks.map { it.videoId })

        /** Adds [tracks] to the playlist in their order; songs already in it stay where they are. */
        fun addAll(
            tracks: List<MusicTrack>,
            playlistId: String,
        ) {
            if (account.has(playlistId)) {
                account.addAll(tracks.map { it.videoId }, playlistId)
                return
            }
            viewModelScope.launch {
                val now = System.currentTimeMillis()
                repository.addVideosToPlaylist(playlistId, tracks.mapIndexed { i, track -> track.toPlaylistVideo(now + i) })
                _savedIds.update { it + playlistId }
            }
        }

        fun createAndAddAll(
            tracks: List<MusicTrack>,
            name: String,
            description: String,
        ) {
            viewModelScope.launch {
                if (account.create(name, description, tracks.map { it.videoId })) return@launch
                val playlistId = UUID.randomUUID().toString()
                repository.createPlaylist(playlistId, name, description, isPrivate = false, isMusic = true)
                val now = System.currentTimeMillis()
                repository.addVideosToPlaylist(playlistId, tracks.mapIndexed { i, track -> track.toPlaylistVideo(now + i) })
                _savedIds.update { it + playlistId }
            }
        }

        fun createAndAdd(
            track: MusicTrack,
            name: String,
            description: String,
        ) {
            viewModelScope.launch {
                if (account.create(name, description, listOf(track.videoId))) return@launch
                val playlistId = UUID.randomUUID().toString()
                repository.createPlaylist(playlistId, name, description, isPrivate = false, isMusic = true)
                repository.addVideoToPlaylist(playlistId, track.toPlaylistVideo(System.currentTimeMillis()))
                _savedIds.update { it + playlistId }
            }
        }
    }
