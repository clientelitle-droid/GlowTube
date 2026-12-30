package io.github.clientelitle.glowplayer.innertube.pages

import io.github.clientelitle.glowplayer.innertube.models.SongItem

data class PlaylistContinuationPage(
    val songs: List<SongItem>,
    val continuation: String?,
)
