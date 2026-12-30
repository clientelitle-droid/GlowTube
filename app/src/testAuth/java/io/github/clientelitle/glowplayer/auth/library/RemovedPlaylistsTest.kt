package io.github.clientelitle.glowplayer.auth.library

import com.google.common.truth.Truth.assertThat
import io.github.clientelitle.glowplayer.data.account.AccountLibraryPlaylist
import io.github.clientelitle.glowplayer.data.model.PlaylistInfo
import org.junit.Test

class RemovedPlaylistsTest {
    private fun playlist(id: String) =
        AccountLibraryPlaylist(PlaylistInfo(id, id, "", 0, "", isPrivate = false, createdAt = 0L), isOwn = true)

    @Test
    fun `a playlist GlowPlayer removed stays out of a stale list for a while, then may show again`() {
        val list = listOf(playlist("kept"), playlist("deleted"))
        val removed = mapOf("deleted" to 1_000L)

        assertThat(list.withoutRemoved(removed, 1_000L + 60_000L).map { it.playlist.id }).containsExactly("kept")
        assertThat(list.withoutRemoved(removed, 1_000L + CHANGED_KEEP_MS).map { it.playlist.id }).containsExactly("kept", "deleted")
    }
}
