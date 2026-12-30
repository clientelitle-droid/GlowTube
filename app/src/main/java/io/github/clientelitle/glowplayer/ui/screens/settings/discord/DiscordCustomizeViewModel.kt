package io.github.clientelitle.glowplayer.ui.screens.settings.discord

import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.discord.DiscordCustomization
import io.github.clientelitle.glowplayer.discord.DiscordPresenceController
import io.github.clientelitle.glowplayer.ui.screens.settings.SettingsViewModel
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import javax.inject.Inject

@HiltViewModel
class DiscordCustomizeViewModel
    @Inject
    constructor(
        private val discord: DiscordPresenceController,
    ) : SettingsViewModel() {
        val customization: StateGlowPlayer<DiscordCustomization> = discord.customization

        fun update(transform: (DiscordCustomization) -> DiscordCustomization) = write { discord.updateCustomization(transform) }
    }
