package io.github.clientelitle.glowplayer.innertube.pages

import io.github.clientelitle.glowplayer.innertube.models.YTItem

data class ArtistItemsContinuationPage(
    val items: List<YTItem>,
    val continuation: String?,
)
