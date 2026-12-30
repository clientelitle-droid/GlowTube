package io.github.clientelitle.glowplayer.innertube.models.response

import io.github.clientelitle.glowplayer.innertube.models.NavigationEndpoint
import kotlinx.serialization.Serializable

@Serializable
data class ResolveUrlResponse(
    val endpoint: NavigationEndpoint? = null,
)
