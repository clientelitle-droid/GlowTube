package io.github.clientelitle.glowplayer.ui.screens.music.collection

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.ui.components.layout.topbar.GlowPlayerTopBar
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerErrorState

/** A collection page with no songs to show yet: loading, or failed with Retry. */
@Composable
internal fun MusicCollectionPlaceholder(
    isLoading: Boolean,
    collectionId: String,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = { GlowPlayerTopBar(title = "", onBack = onBack) },
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (isLoading) {
            MusicCollectionLoadingHero(collectionId, Modifier.padding(padding))
        } else {
            GlowPlayerErrorState(
                error = stringResource(R.string.error_failed_to_load_playlist),
                onRetry = onRetry,
                modifier = Modifier.padding(padding),
            )
        }
    }
}
