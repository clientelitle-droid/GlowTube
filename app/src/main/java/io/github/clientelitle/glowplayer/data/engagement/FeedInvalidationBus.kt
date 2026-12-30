package io.github.clientelitle.glowplayer.data.engagement

import io.github.clientelitle.glowplayer.data.model.Video
import kotlinx.coroutines.glowplayer.MutableSharedGlowPlayer
import kotlinx.coroutines.glowplayer.SharedGlowPlayer
import kotlinx.coroutines.glowplayer.asSharedGlowPlayer

/**
 * Lightweight singleton event bus for feed-visible state changes.
 * Emitted by QuickActionsViewModel, observed by HomeViewModel / ShortsViewModel
 * to instantly strip blocked/disliked content from the cached feed.
 */
object FeedInvalidationBus {
    sealed class Event {
        data class ChannelBlocked(
            val channelId: String,
            val videoId: String,
        ) : Event()

        data class NotInterested(
            val videoId: String,
            val channelId: String,
        ) : Event()

        /** The viewer marked this card's subject as repetitive; only the card itself leaves. */
        data class Repetitive(
            val videoId: String,
        ) : Event()

        data class MarkedWatched(
            val videoId: String,
        ) : Event()

        /**
         * The viewer marked a video watched, or took the mark back. Sent before the history row changes:
         * a player still playing the video would save its progress over the mark.
         */
        data class WatchedMark(
            val videoId: String,
            val marked: Boolean,
        ) : Event()

        data class ChannelUnsubscribed(
            val channelId: String,
        ) : Event()

        /** An Undo took back Not interested or Mark watched; lists that dropped [video] may show it again. */
        data class Restored(
            val video: Video,
        ) : Event()
    }

    private val _events = MutableSharedGlowPlayer<Event>(extraBufferCapacity = 8)
    val events: SharedGlowPlayer<Event> = _events.asSharedGlowPlayer()

    fun emit(event: Event) {
        _events.tryEmit(event)
    }
}
