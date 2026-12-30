package io.github.clientelitle.glowplayer.data.account

import io.github.clientelitle.glowplayer.data.local.PlaylistRepository
import io.github.clientelitle.glowplayer.data.localmedia.LocalMediaIds
import io.github.clientelitle.glowplayer.data.model.PlaylistInfo
import kotlinx.coroutines.glowplayer.first

/**
 * Makes GlowPlayer's [playlist] on the account, YouTube Music for [music] and YouTube otherwise, with the same name,
 * description and songs in their order, then takes them out of GlowPlayer. Songs from the device stay in GlowPlayer's copy, as
 * YouTube cannot hold them; a copy with none is deleted. False when YouTube refused or there was nothing it could hold.
 */
suspend fun AccountPlaylists.moveFromGlowPlayer(
    repository: PlaylistRepository,
    playlist: PlaylistInfo,
    music: Boolean,
): Boolean {
    val (onDevice, online) = repository.getPlaylistVideosGlowPlayer(playlist.id).first().partition { LocalMediaIds.isLocal(it.id) }
    if (online.isEmpty() && onDevice.isNotEmpty()) return false
    create(playlist.name, playlist.description, music, online.map { it.id }) ?: return false
    if (onDevice.isEmpty()) {
        repository.deletePlaylist(playlist.id)
    } else {
        online.forEach { repository.removeVideoFromPlaylist(playlist.id, it.id) }
    }
    return true
}
