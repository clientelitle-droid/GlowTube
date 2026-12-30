package io.github.clientelitle.glowplayer.data.music.podcast

import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.local.VideoHistoryEntry
import io.github.clientelitle.glowplayer.data.local.ViewHistory
import io.github.clientelitle.glowplayer.data.model.toMusicTrack
import io.github.clientelitle.glowplayer.data.music.model.MusicTrack
import io.github.clientelitle.glowplayer.player.PlaybackResumePolicy
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.conflate
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.first
import kotlinx.coroutines.glowplayer.map
import javax.inject.Inject

/** An episode stopped part way, and how much of it is left. */
data class ContinueEpisode(
    val track: MusicTrack,
    val minutesLeft: Int,
)

/** The viewer's podcasts: the shows they saved and the episodes they have not finished. No network. */
class MusicPodcastLibrary
    @Inject
    constructor(
        private val viewHistory: ViewHistory,
        private val preferences: PlayerPreferences,
    ) {
        val shows: GlowPlayer<Set<String>> get() = preferences.musicPodcasts.map { it.shows }.distinctUntilChanged()

        /** Unfinished episodes, the last one played first. */
        val continueListening: GlowPlayer<List<ContinueEpisode>>
            get() =
                combine(preferences.musicPodcasts, viewHistory.invalidations()) { podcasts, _ -> podcasts.episodes }
                    .conflate()
                    .map { episodes ->
                        if (episodes.isEmpty()) emptyList() else unfinished(viewHistory.getEntries(episodes.keys), episodes)
                    }.distinctUntilChanged()

        suspend fun isShow(id: String): Boolean = id in shows.first()

        suspend fun keepShow(id: String) = preferences.updateMusicPodcasts { it.withShow(id) }

        suspend fun dropShow(id: String) = preferences.updateMusicPodcasts { it.withoutShow(id) }
    }

internal fun unfinished(
    entries: List<VideoHistoryEntry>,
    episodes: Map<String, String>,
): List<ContinueEpisode> =
    entries
        .filter { it.isUnfinishedEpisode }
        .sortedByDescending { it.timestamp }
        .take(CONTINUE_LIMIT)
        .map { entry ->
            ContinueEpisode(
                track =
                    entry.toMusicTrack().copy(
                        isVideoSong = true,
                        isPodcastEpisode = true,
                        podcastId = episodes[entry.videoId]?.takeIf(String::isNotBlank),
                    ),
                minutesLeft = ((entry.duration - entry.position + MILLIS_PER_MINUTE - 1) / MILLIS_PER_MINUTE).toInt(),
            )
        }

/** Started and short of the 90 % that marks a video as watched. */
private val VideoHistoryEntry.isUnfinishedEpisode: Boolean
    get() =
        duration > 0L &&
            position < duration * FINISHED_FRACTION &&
            PlaybackResumePolicy.resolveStartPosition(position, duration, resumeAllowed = true) > 0L

private const val CONTINUE_LIMIT = 20
private const val FINISHED_FRACTION = 0.9
private const val MILLIS_PER_MINUTE = 60_000L
