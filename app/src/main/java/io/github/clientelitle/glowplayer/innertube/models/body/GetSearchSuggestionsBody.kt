package io.github.clientelitle.glowplayer.innertube.models.body

import io.github.clientelitle.glowplayer.innertube.models.Context
import kotlinx.serialization.Serializable

@Serializable
data class GetSearchSuggestionsBody(
    val context: Context,
    val input: String,
)
