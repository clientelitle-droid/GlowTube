/*
 * Copyright (C) 2025-2026 GlowPlayer | A-EDev
 *
 * This file is part of GlowPlayer (https://github.com/GlowPlayer-Tube/GlowPlayer).
 */

package io.github.clientelitle.glowplayer.ui.components.music.detail

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.GlowPlayerRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import io.github.clientelitle.glowplayer.data.music.similarity.ArtistLink
import io.github.clientelitle.glowplayer.ui.theme.Dimensions

/** The artist's genres as chips; a tap searches the genre when [onGenreClick] is given. */
@Composable
internal fun ArtistGenres(
    genres: List<String>,
    onGenreClick: ((String) -> Unit)?,
) {
    GlowPlayerRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimensions.ContentPaddingHorizontal)
                .padding(top = 12.dp),
    ) {
        genres.forEach { genre ->
            SuggestionChip(
                onClick = { onGenreClick?.invoke(genre) },
                enabled = onGenreClick != null,
                label = { Text(genre.replaceFirstChar(Char::titlecase)) },
            )
        }
    }
}

/** The artist's official pages, each a chip named after its site that opens it. */
@Composable
internal fun ArtistLinks(links: List<ArtistLink>) {
    val uriHandler = LocalUriHandler.current
    GlowPlayerRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimensions.ContentPaddingHorizontal),
    ) {
        links.forEach { link ->
            AssistChip(
                onClick = { runCatching { uriHandler.openUri(link.url) } },
                label = { Text(siteName(link.url)) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(AssistChipDefaults.IconSize),
                    )
                },
            )
        }
    }
}

/** "https://www.instagram.com/x" as "instagram.com". */
internal fun siteName(url: String): String =
    Uri
        .parse(url)
        .host
        ?.removePrefix("www.")
        ?.takeIf(String::isNotBlank) ?: url
