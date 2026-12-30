package io.github.clientelitle.glowplayer.ui.components.musicplayer.full

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.data.music.artwork.ArtworkChoice
import io.github.clientelitle.glowplayer.data.music.artwork.ArtworkSource
import io.github.clientelitle.glowplayer.data.music.model.MusicTrack
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerNavRow
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerRowGroup
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerSelectionRow
import io.github.clientelitle.glowplayer.ui.components.shared.artworkSourceDescription
import io.github.clientelitle.glowplayer.ui.components.shared.artworkSourceLabel
import io.github.clientelitle.glowplayer.ui.components.shared.flowRowGroupShape
import io.github.clientelitle.glowplayer.ui.components.shared.quickactions.QuickActionsPageHeader
import io.github.clientelitle.glowplayer.ui.components.shared.quickactions.QuickActionsSheet
import io.github.clientelitle.glowplayer.ui.screens.music.AnimatedArtworkViewModel

private val SearchRowSpacing = 12.dp

/** Automatic, each source, then the still cover. */
private val ArtworkChoiceRows: List<ArtworkChoice?> =
    listOf(null) + ArtworkSource.entries.map(::ArtworkChoice) + ArtworkChoice(source = null)

/** What [choice] is called; null is automatic. */
@Composable
internal fun artworkChoiceLabel(choice: ArtworkChoice?): String =
    when {
        choice == null -> stringResource(R.string.animated_artwork_automatic)
        else -> choice.source?.let { stringResource(artworkSourceLabel(it)) } ?: stringResource(R.string.animated_artwork_still)
    }

@Composable
private fun artworkChoiceDescription(choice: ArtworkChoice?): String =
    when {
        choice == null -> stringResource(R.string.animated_artwork_automatic_desc)
        else -> choice.source?.let { stringResource(artworkSourceDescription(it)) } ?: stringResource(R.string.animated_artwork_still_desc)
    }

/**
 * Where [track]'s animated artwork comes from, for this song only, with a page to search for it by other words.
 * It stays open, so the result shows behind it.
 */
@Composable
internal fun AnimatedArtworkSheet(
    track: MusicTrack,
    viewModel: AnimatedArtworkViewModel,
    onDismiss: () -> Unit,
) {
    val choice by remember(track.videoId) { viewModel.choiceFor(track.videoId) }.collectAsStateWithLifecycle(null)
    val nothingFoundFor by viewModel.nothingFoundFor.collectAsStateWithLifecycle()

    var searching by rememberSaveable { mutableStateOf(false) }
    val backToChoices = { searching = false }

    QuickActionsSheet(onDismiss = onDismiss, page = searching, onBack = backToChoices.takeIf { searching }) { sheet ->
        if (searching) {
            ArtworkSearchPage(
                track = track,
                onBack = backToChoices,
                onClose = sheet::close,
                onPicked = { picked ->
                    viewModel.choose(track, picked)
                    searching = false
                },
            )
            return@QuickActionsSheet
        }
        QuickActionsPageHeader(
            title = stringResource(R.string.player_appearance_animated_artwork_title),
            onBack = null,
            onClose = sheet::close,
        )
        GlowPlayerRowGroup {
            ArtworkChoiceRows.forEachIndexed { index, row ->
                val selected = if (row == null) choice == null else choice != null && row.source == choice?.source
                val asksASource = row == null || row.source != null
                GlowPlayerSelectionRow(
                    title = artworkChoiceLabel(row),
                    supportingText =
                        if (selected && asksASource && nothingFoundFor == track.videoId) {
                            stringResource(R.string.animated_artwork_nothing_found)
                        } else {
                            choice?.pick?.label?.takeIf { selected } ?: artworkChoiceDescription(row)
                        },
                    selected = selected,
                    onClick = { viewModel.choose(track, row) },
                    shape = flowRowGroupShape(index = index, count = ArtworkChoiceRows.size),
                )
            }
        }
        Spacer(Modifier.height(SearchRowSpacing))
        GlowPlayerRowGroup {
            GlowPlayerNavRow(
                title = stringResource(R.string.animated_artwork_search),
                leadingIcon = Icons.Outlined.Search,
                onClick = { searching = true },
                shape = flowRowGroupShape(index = 0, count = 1),
            )
        }
    }
}
