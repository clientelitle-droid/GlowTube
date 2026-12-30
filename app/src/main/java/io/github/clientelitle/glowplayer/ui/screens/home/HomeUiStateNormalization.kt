package io.github.clientelitle.glowplayer.ui.screens.home

import io.github.clientelitle.glowplayer.data.local.VideoHistoryEntry
import io.github.clientelitle.glowplayer.data.model.Video
import io.github.clientelitle.glowplayer.data.model.distinctByNonBlankKeyOrSelf

internal fun HomeUiState.withUniqueLazyContent(): HomeUiState {
    val uniqueVideos = videos.distinctByNonBlankKeyOrSelf(Video::id)
    val uniqueShorts = shorts.distinctByNonBlankKeyOrSelf(Video::id)
    val uniqueHistory = continueWatchingVideos.distinctByNonBlankKeyOrSelf(VideoHistoryEntry::videoId)
    return if (
        uniqueVideos === videos &&
        uniqueShorts === shorts &&
        uniqueHistory === continueWatchingVideos
    ) {
        this
    } else {
        copy(
            videos = uniqueVideos,
            shorts = uniqueShorts,
            continueWatchingVideos = uniqueHistory,
        )
    }
}

/** The state after a load that brought no videos: a feed already on screen stays, an empty page carries [error]. */
internal fun HomeUiState.settledWithoutFeed(error: String): HomeUiState =
    if (isGlowPlayerFeed && videos.isNotEmpty()) {
        copy(isLoading = false, isRefreshing = false, error = null)
    } else {
        copy(isLoading = false, isRefreshing = false, hasMorePages = false, isGlowPlayerFeed = false, error = error)
    }
