package io.github.clientelitle.glowplayer.ui.screens.settings.notifications

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.data.local.InboxSource
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerChoice
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerChoiceDialog

private fun InboxSource.labelRes(): Int =
    when (this) {
        InboxSource.ALL -> R.string.notif_inbox_all
        InboxSource.BELLED -> R.string.notif_inbox_belled
    }

/** Which channels fill the inbox, as its picker names it. */
@Composable
internal fun inboxSourceLabel(source: InboxSource): String = stringResource(source.labelRes())

/** The picker for which followed channels the inbox lists new uploads from. */
@Composable
internal fun InboxSourceDialog(
    selected: InboxSource,
    onSelect: (InboxSource) -> Unit,
    onDismiss: () -> Unit,
) {
    GlowPlayerChoiceDialog(
        title = stringResource(R.string.notif_inbox_title),
        description = stringResource(R.string.notif_inbox_dialog_body),
        options = InboxSource.entries.map { GlowPlayerChoice(it, stringResource(it.labelRes())) },
        selected = selected,
        onSelect = onSelect,
        onDismiss = onDismiss,
    )
}
