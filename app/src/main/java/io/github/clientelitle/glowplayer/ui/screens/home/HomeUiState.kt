package io.github.clientelitle.glowplayer.ui.screens.home

import io.github.clientelitle.glowplayer.data.local.VideoHistoryEntry
import io.github.clientelitle.glowplayer.data.model.Video
import io.github.clientelitle.glowplayer.innertube.pages.renderer.CommunityPost

data class HomeUiState(
    val videos: List<Video> = emptyList(),
    val shorts: List<Video> = emptyList(),
    /** Posts the signed-in account's feed mixes in; GlowPlayer's own feed has none. */
    val posts: List<CommunityPost> = emptyList(),
    val continueWatchingVideos: List<VideoHistoryEntry> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasMorePages: Boolean = true,
    /** The last load-more found nothing because its requests failed; the feed stays open for a retry. */
    val loadMoreFailed: Boolean = false,
    val error: String? = null,
    val isGlowPlayerFeed: Boolean = false,
    val lastRefreshTime: Long = 0L,
    /** Why each card is on Home; channel memory cards also say so under their title. */
    val origins: Map<String, HomeCardOrigin> = emptyMap(),
    /** "Read watched titles" is on, which a search card's Details says. */
    val readsTitles: Boolean = false,
    /** The new feed held back while the cached one is on screen at launch (#1447). */
    val pendingFeed: HomePendingFeed? = null,
)
