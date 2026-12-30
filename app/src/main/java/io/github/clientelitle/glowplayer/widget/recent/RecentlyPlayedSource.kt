package io.github.clientelitle.glowplayer.widget.recent

import androidx.glance.appwidget.GlanceAppWidget
import io.github.clientelitle.glowplayer.data.local.ContinueWatchingRule
import io.github.clientelitle.glowplayer.data.local.VideoHistoryEntry
import io.github.clientelitle.glowplayer.data.local.ViewHistory
import io.github.clientelitle.glowplayer.widget.core.refresh.WidgetContentKey
import io.github.clientelitle.glowplayer.widget.core.refresh.WidgetContentSource
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecentlyPlayedSource
    @Inject
    constructor(
        private val viewHistory: ViewHistory,
    ) : WidgetContentSource {
        override val key = WidgetContentKey.RECENTLY_PLAYED
        override val widget: GlanceAppWidget get() = RecentlyPlayedWidget()

        suspend fun entries(): List<VideoHistoryEntry> =
            continuable(viewHistory.getRecentVideoHistory(SCANNED_ITEMS, includeShorts = false))

        // Progress is saved every few seconds while a video plays; only a visible step on the bar counts.
        override fun changes(): GlowPlayer<Unit> =
            viewHistory
                .observeRecentVideoHistory(SCANNED_ITEMS, includeShorts = false)
                .map { signatureOf(continuable(it)) }
                .distinctUntilChanged()
                .map { }

        override suspend fun signature(): String = signatureOf(entries())

        companion object {
            const val MAX_ITEMS = 8

            // Finished videos are skipped, so more rows are read than are shown.
            private const val SCANNED_ITEMS = 40

            internal fun continuable(recent: List<VideoHistoryEntry>): List<VideoHistoryEntry> =
                recent
                    .filter { ContinueWatchingRule.canContinue(it.isShort, it.position, it.duration) }
                    .take(MAX_ITEMS)

            internal fun signatureOf(entries: List<VideoHistoryEntry>): String =
                entries.joinToString(",") { "${it.videoId}:${progressStep(it.position, it.duration)}" }

            internal fun progressStep(
                positionMs: Long,
                durationMs: Long,
            ): Int = if (durationMs <= 0L) 0 else (positionMs.coerceIn(0L, durationMs) * PROGRESS_STEPS / durationMs).toInt()

            private const val PROGRESS_STEPS = 20L
        }
    }
