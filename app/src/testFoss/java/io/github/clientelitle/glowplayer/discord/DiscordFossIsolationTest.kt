package io.github.clientelitle.glowplayer.discord

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DiscordFossIsolationTest {
    @Test
    fun `foss classpath excludes functional Discord implementation`() {
        val forbiddenClasses = listOf(
            "io.github.clientelitle.glowplayer.discord.DiscordTokenStore",
            "io.github.clientelitle.glowplayer.discord.DiscordAuthTokens",
            "io.github.clientelitle.glowplayer.discord.DiscordPlaybackSource",
            "io.github.clientelitle.glowplayer.discord.DiscordPresenceCoordinator",
            "io.github.clientelitle.glowplayer.discord.KizzyDiscordPresenceTransport",
            "io.github.clientelitle.glowplayer.discord.KizzyGatewayProtocol",
        )

        forbiddenClasses.forEach { className ->
            assertThat(runCatching { Class.forName(className) }.isFailure).isTrue()
        }
    }

    @Test
    fun `foss runtime reports Discord unavailable`() {
        assertThat(DiscordPresenceRuntime.settingsState.value.isAvailable).isFalse()
        assertThat(DiscordPresenceRuntime.settingsState.value.isEnabled).isFalse()
        assertThat(DiscordPresenceRuntime.settingsState.value.summary)
            .isEqualTo(DiscordSettingsSummary.UNAVAILABLE)
    }
}
