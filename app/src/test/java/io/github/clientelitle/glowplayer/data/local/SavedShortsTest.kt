package io.github.clientelitle.glowplayer.data.local

import com.google.common.truth.Truth.assertThat
import io.github.clientelitle.glowplayer.data.account.AccountLibrary
import io.github.clientelitle.glowplayer.data.account.AccountList
import io.github.clientelitle.glowplayer.data.account.AccountListRead
import io.github.clientelitle.glowplayer.data.model.Video
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.glowplayer.first
import kotlinx.coroutines.glowplayer.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.Optional

class SavedShortsTest {
    private fun short(id: String) = mockk<Video>(relaxed = true) { every { this@mockk.id } returns id }

    private val playlists: PlaylistRepository =
        mockk(relaxed = true) {
            every { getSavedShortsGlowPlayer() } returns flowOf(listOf(short("mine"), short("both")))
            coEvery { takeVideosFromPlaylist(any(), any()) } returns emptyList()
        }
    private val library: AccountLibrary =
        mockk(relaxed = true) {
            every { read(AccountList.SAVED_SHORTS) } returns
                flowOf(AccountListRead(listOf(short("both"), short("theirs"))))
        }

    @Test
    fun `the account's saved Shorts follow GlowPlayer's own`() =
        runTest(UnconfinedTestDispatcher()) {
            val saved = SavedShorts(playlists, Optional.of(library), backgroundScope)
            assertThat(saved.videos.first().map { it.id }).containsExactly("mine", "both", "theirs").inOrder()
        }

    @Test
    fun `a Short only the account saved is taken out there, and a new one is saved in GlowPlayer`() =
        runTest(UnconfinedTestDispatcher()) {
            val saved = SavedShorts(playlists, Optional.of(library), backgroundScope)

            assertThat(saved.toggle(short("theirs"))).isFalse()
            coVerify { library.remove(AccountList.SAVED_SHORTS, setOf("theirs")) }

            val new = short("new")
            assertThat(saved.toggle(new)).isTrue()
            coVerify { playlists.addToSavedShorts(new) }
        }

    @Test
    fun `without sign-in nothing taken out says nothing was saved`() =
        runTest(UnconfinedTestDispatcher()) {
            val saved = SavedShorts(playlists, Optional.empty(), backgroundScope)
            assertThat(saved.videos.first().map { it.id }).containsExactly("mine", "both").inOrder()
            assertThat(saved.remove("other")).isNull()
        }
}
