package io.github.clientelitle.glowplayer.ui.screens.settings.home

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import io.github.clientelitle.glowplayer.BuildConfig
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.data.recommendation.GlowPlayerPersona
import io.github.clientelitle.glowplayer.ui.components.settings.SettingsDestination
import io.github.clientelitle.glowplayer.ui.components.settings.SettingsGroupScope
import io.github.clientelitle.glowplayer.ui.components.settings.SettingsListScope
import io.github.clientelitle.glowplayer.ui.components.settings.SettingsTarget
import io.github.clientelitle.glowplayer.ui.components.settings.nav
import io.github.clientelitle.glowplayer.ui.components.settings.switch
import io.github.clientelitle.glowplayer.ui.components.shared.DeepGlowPlayerState
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerNavRow
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerSwitchRow
import io.github.clientelitle.glowplayer.ui.components.shared.deepGlowPlayerStatus
import io.github.clientelitle.glowplayer.ui.screens.settings.index.DestinationIndex
import io.github.clientelitle.glowplayer.ui.screens.settings.index.HomeIndex

@Immutable
internal data class SettingsHomeState(
    val selected: SettingsDestination?,
    val persona: GlowPlayerPersona?,
    val deepGlowPlayer: DeepGlowPlayerState,
    /** Shown on the update row while a check the user started is running; null when idle. */
    val updateCheckingLabel: String?,
    /** Attached to the [selected] page's row, so a host can return focus to it. */
    val selectedRowFocus: FocusRequester? = null,
)

internal class SettingsHomeActions(
    val onOpen: (SettingsTarget) -> Unit,
    val onOpenDonations: () -> Unit,
    val onDeepGlowPlayerChange: (Boolean) -> Unit,
    val onDurationClick: () -> Unit,
    val onSaveHistoryChange: (Boolean) -> Unit,
    val onScrobbleChange: (Boolean) -> Unit,
    val onShowOnSearchChange: (Boolean) -> Unit,
    val onCheckForUpdates: () -> Unit,
)

/** The settings list when no search is running. */
internal fun SettingsListScope.homeContent(
    state: SettingsHomeState,
    actions: SettingsHomeActions,
) {
    item(HomeIndex.persona.key) {
        PersonaEntryCard(
            persona = state.persona,
            selected = state.selected == SettingsDestination.TASTE,
            onOpen = { actions.onOpen(SettingsTarget(SettingsDestination.TASTE)) },
            modifier = state.selectedFocusModifier(SettingsDestination.TASTE),
        )
    }

    fun SettingsGroupScope.page(destination: SettingsDestination) =
        nav(
            entry = DestinationIndex.entry(destination),
            onClick = { actions.onOpen(SettingsTarget(destination)) },
            icon = destinationIcon(destination),
            selected = state.selected == destination,
            showChevron = state.selected == null,
            modifier = state.selectedFocusModifier(destination),
        )

    // TV Home has no logo to long-press.
    val deepGlowPlayerHint = R.string.deep_glowplayer_long_press_hint.takeUnless { onTv }
    group(key = "home.engine", header = R.string.settings_glowplayer_engine_header, footer = deepGlowPlayerHint) {
        row(HomeIndex.deepGlowPlayer.key) { shape ->
            GlowPlayerSwitchRow(
                title = stringResource(HomeIndex.deepGlowPlayer.title),
                supportingText = deepGlowPlayerStatus(state.deepGlowPlayer) ?: stringResource(R.string.deep_glowplayer_mode_subtitle),
                checked = state.deepGlowPlayer.active,
                onCheckedChange = actions.onDeepGlowPlayerChange,
                leadingIcon = HomeRowIcons.DeepGlowPlayer,
                shape = shape,
            )
        }
        row(HomeIndex.deepGlowPlayerDuration.key) { shape ->
            GlowPlayerNavRow(
                title = stringResource(HomeIndex.deepGlowPlayerDuration.title),
                supportingText = deepGlowPlayerDurationLabel(state.deepGlowPlayer.expireHours),
                onClick = actions.onDurationClick,
                leadingIcon = HomeRowIcons.DeepGlowPlayerDuration,
                shape = shape,
            )
        }
        switch(
            HomeIndex.deepGlowPlayerHistory,
            checked = state.deepGlowPlayer.saveToHistory,
            onCheckedChange = actions.onSaveHistoryChange,
            icon = HomeRowIcons.DeepGlowPlayerHistory,
        )
        switch(
            HomeIndex.deepGlowPlayerScrobble,
            checked = state.deepGlowPlayer.scrobble,
            onCheckedChange = actions.onScrobbleChange,
            icon = HomeRowIcons.DeepGlowPlayerScrobble,
        )
        switch(
            HomeIndex.deepGlowPlayerOnSearch,
            checked = state.deepGlowPlayer.showOnSearch,
            onCheckedChange = actions.onShowOnSearchChange,
            icon = HomeRowIcons.DeepGlowPlayerOnSearch,
        )
        page(SettingsDestination.TOPICS)
    }
    group(key = "home.look", header = R.string.settings_group_look) {
        page(SettingsDestination.APPEARANCE)
        page(SettingsDestination.LANGUAGE_REGION)
        page(SettingsDestination.WIDGETS)
    }
    group(key = "home.watching", header = R.string.settings_group_watching) {
        page(SettingsDestination.PLAYBACK)
        page(SettingsDestination.QUALITY)
        page(SettingsDestination.CONTENT)
        page(SettingsDestination.INTEGRATIONS)
    }
    group(key = "home.data", header = R.string.settings_group_data) {
        page(SettingsDestination.PROFILES)
        page(SettingsDestination.BACKUP)
        page(SettingsDestination.SYNC)
        page(SettingsDestination.HISTORY)
        page(SettingsDestination.DOWNLOADS)
    }
    group(key = "home.system", header = R.string.settings_group_system) {
        page(SettingsDestination.NOTIFICATIONS)
        page(SettingsDestination.NETWORK)
        page(SettingsDestination.WELLBEING)
        page(SettingsDestination.SECURITY)
    }
    group(key = "home.about", header = R.string.settings_header_about) {
        page(SettingsDestination.ABOUT)
        page(SettingsDestination.DIAGNOSTICS)
        if (BuildConfig.UPDATER_ENABLED) {
            nav(
                HomeIndex.checkForUpdates,
                onClick = actions.onCheckForUpdates,
                value = state.updateCheckingLabel,
                enabled = state.updateCheckingLabel == null,
                showChevron = false,
                icon = HomeRowIcons.Updates,
            )
        }
        nav(HomeIndex.support, onClick = actions.onOpenDonations, icon = HomeRowIcons.Support)
    }
}

private fun SettingsHomeState.selectedFocusModifier(destination: SettingsDestination): Modifier =
    selectedRowFocus?.takeIf { selected == destination }?.let { Modifier.focusRequester(it) } ?: Modifier
