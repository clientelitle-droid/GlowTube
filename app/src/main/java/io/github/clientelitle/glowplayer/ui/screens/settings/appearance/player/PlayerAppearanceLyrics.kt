package io.github.clientelitle.glowplayer.ui.screens.settings.appearance.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.data.local.LyricsBackgroundStyle
import io.github.clientelitle.glowplayer.data.local.LyricsGlow
import io.github.clientelitle.glowplayer.ui.components.musicplayer.lyrics.LyricsAlignments
import io.github.clientelitle.glowplayer.ui.components.musicplayer.lyrics.lyricsAlignmentLabel
import io.github.clientelitle.glowplayer.ui.components.musicplayer.lyrics.lyricsAnimationLabel
import io.github.clientelitle.glowplayer.ui.components.musicplayer.lyrics.lyricsBackgroundLabel
import io.github.clientelitle.glowplayer.ui.components.musicplayer.lyrics.lyricsColourLabel
import io.github.clientelitle.glowplayer.ui.components.musicplayer.lyrics.lyricsGlowLabel
import io.github.clientelitle.glowplayer.ui.components.settings.SettingsListScope
import io.github.clientelitle.glowplayer.ui.components.settings.choice
import io.github.clientelitle.glowplayer.ui.components.settings.switch
import io.github.clientelitle.glowplayer.ui.components.settings.toggleGroup
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerToggleOption
import io.github.clientelitle.glowplayer.ui.screens.settings.index.PlayerAppearanceIndex

/** The choices the lyrics group offers, resolved once per screen. */
@Immutable
internal class LyricsLookOptions(
    val glow: List<GlowPlayerToggleOption<LyricsGlow>>,
    val background: List<GlowPlayerToggleOption<LyricsBackgroundStyle>>,
    val alignment: List<GlowPlayerToggleOption<String>>,
)

@Composable
internal fun rememberLyricsLookOptions(): LyricsLookOptions =
    LyricsLookOptions(
        glow = LyricsGlow.entries.map { GlowPlayerToggleOption(it, stringResource(lyricsGlowLabel(it))) },
        background = LyricsBackgroundStyle.entries.map { GlowPlayerToggleOption(it, stringResource(lyricsBackgroundLabel(it))) },
        alignment = LyricsAlignments.map { GlowPlayerToggleOption(it, stringResource(lyricsAlignmentLabel(it))) },
    )

/** How synced lyrics look and move, beside the music player's other looks. */
internal fun SettingsListScope.lyricsLookGroup(
    viewModel: PlayerAppearanceViewModel,
    options: LyricsLookOptions,
    onAnimationClick: () -> Unit,
    onColourClick: () -> Unit,
) = group(key = "player_appearance.lyrics", header = R.string.settings_section_lyrics) {
    choice(PlayerAppearanceIndex.lyricsAnimation, onClick = onAnimationClick) {
        val style by viewModel.lyricsAnimationStyle.collectAsStateWithLifecycle()
        stringResource(lyricsAnimationLabel(style))
    }
    choice(PlayerAppearanceIndex.lyricsColour, onClick = onColourClick) {
        val colour by viewModel.lyricsColour.collectAsStateWithLifecycle()
        stringResource(lyricsColourLabel(colour))
    }
    toggleGroup(PlayerAppearanceIndex.lyricsGlow, options.glow, viewModel.lyricsGlow, viewModel::setLyricsGlow)
    switch(PlayerAppearanceIndex.lyricsBlurOtherLines, viewModel.lyricsBlurOtherLines, viewModel::setLyricsBlurOtherLines)
    toggleGroup(PlayerAppearanceIndex.lyricsBackground, options.background, viewModel.lyricsBackground, viewModel::setLyricsBackground)
    toggleGroup(PlayerAppearanceIndex.lyricsAlignment, options.alignment, viewModel.lyricsTextAlign, viewModel::setLyricsTextAlign)
}
