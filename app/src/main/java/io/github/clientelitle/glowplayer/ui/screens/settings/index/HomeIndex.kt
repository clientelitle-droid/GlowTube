package io.github.clientelitle.glowplayer.ui.screens.settings.index

import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.ui.components.settings.SettingAvailability
import io.github.clientelitle.glowplayer.ui.components.settings.SettingEntry
import io.github.clientelitle.glowplayer.ui.components.settings.SettingsDestination

/** Options that live directly on the settings list rather than on a page of their own. */
internal object HomeIndex {
    private val home = SettingsDestination.HOME

    val persona =
        SettingEntry(
            key = "home.persona",
            title = R.string.taste_title,
            summary = R.string.taste_summary,
            section = R.string.settings_glowplayer_engine_header,
            destination = home,
        )
    val deepGlowPlayer =
        SettingEntry(
            key = "home.deep_flow",
            title = R.string.deep_glowplayer_mode_title,
            summary = R.string.deep_glowplayer_mode_subtitle,
            section = R.string.settings_glowplayer_engine_header,
            destination = home,
        )
    val deepGlowPlayerDuration =
        SettingEntry(
            key = "home.deep_glowplayer_duration",
            title = R.string.deep_glowplayer_expire_duration_title,
            section = R.string.settings_glowplayer_engine_header,
            destination = home,
        )
    val deepGlowPlayerHistory =
        SettingEntry(
            key = "home.deep_glowplayer_history",
            title = R.string.deep_glowplayer_save_history_title,
            summary = R.string.deep_glowplayer_save_history_subtitle,
            section = R.string.settings_glowplayer_engine_header,
            destination = home,
        )
    val deepGlowPlayerScrobble =
        SettingEntry(
            key = "home.deep_glowplayer_scrobble",
            title = R.string.deep_glowplayer_scrobble_title,
            summary = R.string.deep_glowplayer_scrobble_subtitle,
            section = R.string.settings_glowplayer_engine_header,
            destination = home,
        )
    val deepGlowPlayerOnSearch =
        SettingEntry(
            key = "home.deep_glowplayer_on_search",
            title = R.string.deep_glowplayer_on_search_title,
            summary = R.string.deep_glowplayer_on_search_subtitle,
            section = R.string.settings_glowplayer_engine_header,
            destination = home,
        )
    val checkForUpdates =
        SettingEntry(
            key = "home.updates",
            title = R.string.check_for_updates,
            summary = R.string.check_for_updates_subtitle,
            section = R.string.settings_header_about,
            destination = home,
            availability = SettingAvailability.GithubOnly,
        )
    val support =
        SettingEntry(
            key = "home.support",
            title = R.string.settings_item_support,
            summary = R.string.settings_item_support_subtitle,
            section = R.string.settings_header_about,
            destination = home,
        )

    /** The persona card is found through Your taste's own destination entry, not listed twice. */
    val all = listOf(deepGlowPlayer, deepGlowPlayerDuration, deepGlowPlayerHistory, deepGlowPlayerScrobble, deepGlowPlayerOnSearch, checkForUpdates, support)
}
