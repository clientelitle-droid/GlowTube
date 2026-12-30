package io.github.clientelitle.glowplayer.ui.screens.music

import io.github.clientelitle.glowplayer.data.local.ChannelSubscription
import io.github.clientelitle.glowplayer.data.local.SubscriptionRepository
import io.github.clientelitle.glowplayer.data.music.model.ArtistDetails
import kotlinx.coroutines.glowplayer.firstOrNull

/**
 * The ids an artist can be followed under: its page's and its Subscribe button's channel, which YouTube Music can make
 * two different channels. A follow made in YouTube's apps lands on the second.
 */
internal fun artistFollowIds(
    pageId: String,
    subscribeChannelId: String?,
): Set<String> = setOfNotNull(pageId.takeIf(String::isNotBlank), subscribeChannelId?.takeIf(String::isNotBlank))

/** Whether GlowPlayer follows the artist under any of [ids]. */
internal suspend fun SubscriptionRepository.followsAny(ids: Set<String>): Boolean = ids.any { isSubscribed(it).firstOrNull() == true }

/** Follows [artist] under its page id, or stops following it under every id it is followed under. */
internal suspend fun SubscriptionRepository.setFollowsArtist(
    artist: ArtistDetails,
    follow: Boolean,
) {
    if (follow) {
        subscribe(
            ChannelSubscription(
                channelId = artist.channelId,
                channelName = artist.name,
                channelThumbnail = artist.thumbnailUrl,
                isMusic = true,
            ),
        )
    } else {
        artistFollowIds(artist.channelId, artist.subscribeChannelId).forEach { unsubscribe(it) }
    }
}
