package io.github.clientelitle.glowplayer.ui.screens.shorts

import io.github.clientelitle.glowplayer.data.engagement.VideoEngagementUseCase
import io.github.clientelitle.glowplayer.data.local.SavedShorts
import io.github.clientelitle.glowplayer.data.model.ShortVideo
import io.github.clientelitle.glowplayer.data.model.toVideo
import io.github.clientelitle.glowplayer.data.recommendation.GlowPlayerNeuroEngine
import io.github.clientelitle.glowplayer.data.recommendation.InteractionType
import io.github.clientelitle.glowplayer.data.shorts.log.ShortsReelEvent
import io.github.clientelitle.glowplayer.utils.PerformanceDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.first
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.launch

/** The like, subscribe and save state of the reels on screen, and the toggles that change it. */
internal class ShortsEngagementState(
    private val scope: CoroutineScope,
    private val engagement: VideoEngagementUseCase,
    private val savedShorts: SavedShorts,
    private val onAction: (ShortVideo, ShortsReelEvent) -> Unit = { _, _ -> },
) {
    private val savedShortIds = MutableStateGlowPlayer<Set<String>>(emptySet())

    fun collectSavedShorts() {
        scope.launch(PerformanceDispatcher.diskIO) {
            savedShorts.videos.collect { savedVideos ->
                savedShortIds.value = savedVideos.map { it.id }.toSet()
            }
        }
    }

    /**
     * `WhileSubscribed` matters here: the page calls this from `remember(video.id)`, so a
     * hand-rolled `launch { collect { } }` left one permanent Room observer per short scrolled
     * past — a few hundred of them after a long session, every one waking on every write.
     */
    fun isLiked(videoId: String): StateGlowPlayer<Boolean> =
        engagement
            .likeState(videoId)
            .map { it == "LIKED" }
            .stateIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = false,
            )

    fun isSubscribed(channelId: String): StateGlowPlayer<Boolean> =
        engagement
            .subscriptionState(channelId)
            .stateIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = false,
            )

    fun isSaved(videoId: String): StateGlowPlayer<Boolean> =
        savedShortIds
            .map { it.contains(videoId) }
            .stateIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = savedShortIds.value.contains(videoId),
            )

    /**
     * Liking a short carries no learning signal: the deliberate "more like this" action is
     * what feeds the engine, and firing on the like too would double-count it.
     */
    suspend fun toggleLike(short: ShortVideo) {
        val video = short.toVideo()
        if (engagement.likeState(video.id).first() == "LIKED") {
            engagement.removeLike(video.id)
            onAction(short, ShortsReelEvent.UNLIKED)
        } else {
            engagement.like(video)
            onAction(short, ShortsReelEvent.LIKED)
        }
    }

    suspend fun toggleSubscription(
        channelId: String,
        channelName: String,
        channelThumbnail: String,
    ) = engagement.toggleSubscription(channelId, channelName, channelThumbnail)

    fun toggleSave(short: ShortVideo) {
        scope.launch(PerformanceDispatcher.diskIO) {
            val video = short.toVideo()
            val saved = savedShorts.toggle(video)
            onAction(short, if (saved) ShortsReelEvent.SAVED else ShortsReelEvent.UNSAVED)
            if (saved) {
                runCatching {
                    GlowPlayerNeuroEngine.onVideoInteraction(video.copy(isShort = true), InteractionType.SAVED)
                }
            }
        }
    }
}
