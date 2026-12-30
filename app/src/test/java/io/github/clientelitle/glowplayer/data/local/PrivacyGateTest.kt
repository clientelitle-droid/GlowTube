package io.github.clientelitle.glowplayer.data.local

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PrivacyGateTest {
    private fun gate(
        deepGlowPlayer: Boolean,
        historyPaused: Boolean = false,
        scrobbleDuringDeepGlowPlayer: Boolean = false,
    ) = PrivacyGate(
        deepGlowPlayerActive = { deepGlowPlayer },
        watchHistoryPaused = { historyPaused },
        scrobbleDuringDeepGlowPlayer = { scrobbleDuringDeepGlowPlayer },
    )

    @Test
    fun `scrobbling runs while Deep GlowPlayer is off`() =
        runTest {
            assertThat(gate(deepGlowPlayer = false).allowsScrobbling()).isTrue()
        }

    @Test
    fun `Deep GlowPlayer stops scrobbling by default`() =
        runTest {
            assertThat(gate(deepGlowPlayer = true).allowsScrobbling()).isFalse()
        }

    @Test
    fun `Deep GlowPlayer scrobbles when the user chose to`() =
        runTest {
            assertThat(gate(deepGlowPlayer = true, scrobbleDuringDeepGlowPlayer = true).allowsScrobbling()).isTrue()
        }

    @Test
    fun `searches are saved while Deep GlowPlayer is off`() =
        runTest {
            assertThat(gate(deepGlowPlayer = false).allowsSearchHistory()).isTrue()
        }

    @Test
    fun `Deep GlowPlayer keeps searches out of history`() =
        runTest {
            assertThat(gate(deepGlowPlayer = true).allowsSearchHistory()).isFalse()
        }

    @Test
    fun `paused watch history does not change what Deep GlowPlayer does to searches`() =
        runTest {
            assertThat(gate(deepGlowPlayer = false, historyPaused = true).allowsSearchHistory()).isTrue()
            assertThat(gate(deepGlowPlayer = true, historyPaused = true).allowsSearchHistory()).isFalse()
        }

    @Test
    fun `the gate reports both settings as they are`() =
        runTest {
            val gate = gate(deepGlowPlayer = true, historyPaused = true)

            assertThat(gate.isDeepGlowPlayerActive()).isTrue()
            assertThat(gate.isWatchHistoryPaused()).isTrue()
        }

    @Test
    fun `songs join the listening history only with Deep GlowPlayer off and history running`() =
        runTest {
            assertThat(gate(deepGlowPlayer = false).allowsListeningHistory()).isTrue()
            assertThat(gate(deepGlowPlayer = true).allowsListeningHistory()).isFalse()
            assertThat(gate(deepGlowPlayer = false, historyPaused = true).allowsListeningHistory()).isFalse()
            assertThat(gate(deepGlowPlayer = true, historyPaused = true).allowsListeningHistory()).isFalse()
        }
}
