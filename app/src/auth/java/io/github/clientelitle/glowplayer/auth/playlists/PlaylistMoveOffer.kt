package io.github.clientelitle.glowplayer.auth.playlists

import io.github.clientelitle.glowplayer.auth.account.AccountSettings
import io.github.clientelitle.glowplayer.auth.account.accountDigest
import io.github.clientelitle.glowplayer.auth.library.KeptPlaylists
import io.github.clientelitle.glowplayer.data.account.AccountPlaylists
import io.github.clientelitle.glowplayer.data.account.moveFromGlowPlayer
import io.github.clientelitle.glowplayer.data.local.PlaylistRepository
import io.github.clientelitle.glowplayer.data.localmedia.LocalMediaIds
import io.github.clientelitle.glowplayer.data.model.PlaylistInfo
import io.github.clientelitle.glowplayer.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.glowplayer.first
import javax.inject.Inject
import javax.inject.Singleton

/** One of GlowPlayer's own playlists the account can take, and whether it goes to YouTube Music. */
data class MovablePlaylist(
    val playlist: PlaylistInfo,
    val music: Boolean,
)

/** How a move of GlowPlayer's playlists to the account went. */
data class MoveReport(
    val moved: Int,
    val refused: Int,
)

/**
 * The offer made once per signed-in account to move GlowPlayer's own playlists to it, so the official apps show them too:
 * music ones to YouTube Music, video ones to YouTube. Answering either way, or a move, settles it for that account;
 * each playlist's Library menu still offers the move later.
 */
@Singleton
class PlaylistMoveOffer
    @Inject
    constructor(
        private val settings: AccountSettings,
        private val repository: PlaylistRepository,
        private val playlists: AccountPlaylists,
        private val kept: KeptPlaylists,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        /** GlowPlayer's playlists to offer [account], bar the ones kept from it; empty when it was already asked or there are none. */
        suspend fun offerFor(account: String): List<MovablePlaylist> {
            if (accountDigest(account) in settings.moveOffered.first()) return emptyList()
            val video = repository.getUserCreatedVideoPlaylistsGlowPlayer().first().map { MovablePlaylist(it, music = false) }
            val music = repository.getUserCreatedMusicPlaylistsGlowPlayer().first().map { MovablePlaylist(it, music = true) }
            val fromAccount = kept.idsOf(account)
            return (music + video).filter { candidate ->
                candidate.playlist.id !in FixedIds && candidate.playlist.id !in fromAccount &&
                    repository.holdsOnlineSongs(candidate.playlist.id)
            }
        }

        suspend fun decline(account: String) = settings.setMoveOffered(accountDigest(account))

        /** Moves [movable] one at a time, in the app's scope so leaving the screen does not cut a move in half. */
        suspend fun accept(
            account: String,
            movable: List<MovablePlaylist>,
        ): MoveReport {
            settings.setMoveOffered(accountDigest(account))
            return scope
                .async {
                    val moved = movable.count { playlists.moveFromGlowPlayer(repository, it.playlist, it.music) }
                    MoveReport(moved, movable.size - moved)
                }.await()
        }

        /** An empty playlist moves too; one holding only songs from the device has nothing YouTube can take. */
        private suspend fun PlaylistRepository.holdsOnlineSongs(playlistId: String): Boolean {
            val songs = getPlaylistVideosGlowPlayer(playlistId).first()
            return songs.isEmpty() || songs.any { !LocalMediaIds.isLocal(it.id) }
        }

        private companion object {
            val FixedIds = setOf(PlaylistRepository.WATCH_LATER_ID, PlaylistRepository.SAVED_SHORTS_ID)
        }
    }
