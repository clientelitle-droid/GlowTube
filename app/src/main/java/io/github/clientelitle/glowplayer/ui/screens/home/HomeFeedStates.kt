package io.github.clientelitle.glowplayer.ui.screens.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerEmptyState

@Composable
internal fun HomeFeedDisabledState(modifier: Modifier = Modifier) {
    GlowPlayerEmptyState(
        title = stringResource(R.string.content_settings_home_feed_disabled_title),
        subtitle = stringResource(R.string.content_settings_home_feed_disabled_body),
        icon = Icons.Outlined.SmartDisplay,
        modifier = modifier,
    )
}
