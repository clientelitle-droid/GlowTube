package io.github.clientelitle.glowplayer.data.stats

import com.google.common.truth.Truth.assertThat
import io.github.clientelitle.glowplayer.data.local.PrivacyGate
import kotlinx.coroutines.test.runTest
import org.junit.Test

class RecapEntryTest {
    private fun gate(
        deepGlowPlayer: Boolean,
        historyPaused: Boolean,
    ) = PrivacyGate(
        deepGlowPlayerActive = { deepGlowPlayer },
        watchHistoryPaused = { historyPaused },
        scrobbleDuringDeepGlowPlayer = { false },
    )

    @Test
    fun `everything is recorded when nothing is paused`() =
        runTest {
            RecapEntry.entries.forEach { assertThat(it.allowed(gate(deepGlowPlayer = false, historyPaused = false))).isTrue() }
        }

    @Test
    fun `Deep GlowPlayer keeps searches, actions and views out`() =
        runTest {
            val gate = gate(deepGlowPlayer = true, historyPaused = false)

            assertThat(RecapEntry.ACTIVITY.allowed(gate)).isFalse()
            assertThat(RecapEntry.VIEW.allowed(gate)).isFalse()
        }

    @Test
    fun `paused watch history keeps views out but still counts searches`() =
        runTest {
            val gate = gate(deepGlowPlayer = false, historyPaused = true)

            assertThat(RecapEntry.VIEW.allowed(gate)).isFalse()
            assertThat(RecapEntry.ACTIVITY.allowed(gate)).isTrue()
        }

    @Test
    fun `forgetting stored data always goes through`() =
        runTest {
            assertThat(RecapEntry.FORGET.allowed(gate(deepGlowPlayer = true, historyPaused = true))).isTrue()
        }
}
