package io.github.clientelitle.glowplayer.player

import io.github.clientelitle.glowplayer.data.recommendation.FeedExclusions

/** What the viewer hid, so autoplay picked outside the player screen skips it too. */
fun interface FeedExclusionsSource {
    suspend fun current(): FeedExclusions
}

/** As on Home, a blocked topic does not hide a video from a channel the viewer follows. */
fun followedChannelsExclusions(
    exclusions: suspend () -> FeedExclusions,
    subscribed: suspend () -> Set<String>,
): FeedExclusionsSource = FeedExclusionsSource { exclusions().sparing(subscribed()) }
