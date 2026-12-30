package io.github.clientelitle.glowplayer.data.subscriptions

import io.github.clientelitle.glowplayer.data.local.AppDatabase
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.local.WatchProgressStore
import io.github.clientelitle.glowplayer.data.local.isWatched
import io.github.clientelitle.glowplayer.data.shorts.finishedShortIds
import io.github.clientelitle.glowplayer.di.DeviceDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.flowOn
import kotlinx.coroutines.glowplayer.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SubscriptionWatchedVideos
    @Inject
    constructor(
        private val watchProgress: WatchProgressStore,
        private val playerPreferences: PlayerPreferences,
        @DeviceDb private val database: AppDatabase,
    ) {
        val ids: GlowPlayer<Set<String>> =
            combine(
                watchProgress.videoProgress,
                playerPreferences.hideWatchedVideosFromSubscriptions,
                playerPreferences.watchedThreshold,
                playerPreferences.countImportedAsWatched,
                database.downloadDao().getVideoDownloads(),
            ) { history, hideWatched, threshold, countImported, downloads ->
                if (!hideWatched) return@combine emptySet<String>()
                val downloadedIds = downloads.mapTo(HashSet()) { it.download.videoId }
                history
                    .asSequence()
                    .filter { threshold.isWatched(it.position, it.duration, countImported) || it.videoId in downloadedIds }
                    .map { it.videoId }
                    .toHashSet()
            }.distinctUntilChanged()
                .flowOn(Dispatchers.Default)

        /** Every video with a history entry, finished or only started; their channels get no Quick access dot. */
        val startedIds: GlowPlayer<Set<String>> =
            watchProgress.videoProgress
                .map { history -> history.mapTo(HashSet()) { it.videoId } }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)

        /** Watched reels, for the Shorts shelf and the Shorts queues; governed by the Shorts setting alone. */
        val shortIds: GlowPlayer<Set<String>> =
            combine(
                watchProgress.videoProgress,
                playerPreferences.hideWatchedShorts,
            ) { history, hideWatched ->
                if (hideWatched) history.finishedShortIds() else emptySet()
            }.distinctUntilChanged()
                .flowOn(Dispatchers.Default)
    }
