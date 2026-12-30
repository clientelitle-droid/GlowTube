package io.github.clientelitle.glowplayer.data.account

import io.github.clientelitle.glowplayer.data.local.PlaylistRepository
import io.github.clientelitle.glowplayer.data.model.PlaylistInfo
import io.github.clientelitle.glowplayer.data.model.Video
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.glowplayer.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountPlaylistMoveTest {
    private val playlist = PlaylistInfo("p1", "Road trip", "", 0, "", isPrivate = true, createdAt = 0L)

    private fun video(id: String) = Video(id, id, "", "", "", duration = 0, viewCount = 0L, uploadDate = "")

    private fun repository(vararg ids: String): PlaylistRepository =
        mockk(relaxed = true) { every { getPlaylistVideosGlowPlayer("p1") } returns flowOf(ids.map(::video)) }

    private fun account(made: String?): AccountPlaylists = mockk { coEvery { create(any(), any(), any(), any()) } returns made }

    @Test
    fun `songs move in their order and GlowPlayer's copy is deleted`() =
        runTest {
            val repository = repository("a", "b")
            val account = account("PLnew")
            assertTrue(account.moveFromGlowPlayer(repository, playlist, music = true))
            coVerify { account.create("Road trip", "", true, listOf("a", "b")) }
            coVerify { repository.deletePlaylist("p1") }
        }

    @Test
    fun `songs from the device stay behind in GlowPlayer's copy`() =
        runTest {
            val repository = repository("a", "local_7", "b")
            val account = account("PLnew")
            assertTrue(account.moveFromGlowPlayer(repository, playlist, music = false))
            coVerify { account.create("Road trip", "", false, listOf("a", "b")) }
            coVerify(exactly = 0) { repository.deletePlaylist(any()) }
            coVerify { repository.removeVideoFromPlaylist("p1", "a") }
            coVerify { repository.removeVideoFromPlaylist("p1", "b") }
            coVerify(exactly = 0) { repository.removeVideoFromPlaylist("p1", "local_7") }
        }

    @Test
    fun `a playlist of device songs only is not made on the account`() =
        runTest {
            val repository = repository("local_1")
            val account = account("PLnew")
            assertFalse(account.moveFromGlowPlayer(repository, playlist, music = true))
            coVerify(exactly = 0) { account.create(any(), any(), any(), any()) }
        }

    @Test
    fun `a refused create keeps GlowPlayer's copy whole`() =
        runTest {
            val repository = repository("a")
            assertFalse(account(null).moveFromGlowPlayer(repository, playlist, music = true))
            coVerify(exactly = 0) { repository.deletePlaylist(any()) }
            coVerify(exactly = 0) { repository.removeVideoFromPlaylist(any(), any()) }
        }

    @Test
    fun `an empty playlist moves as an empty one`() =
        runTest {
            val repository = repository()
            val account = account("PLnew")
            assertTrue(account.moveFromGlowPlayer(repository, playlist, music = false))
            coVerify { account.create("Road trip", "", false, emptyList()) }
            coVerify { repository.deletePlaylist("p1") }
        }
}
