package io.github.clientelitle.glowplayer.data.account

import io.github.clientelitle.glowplayer.data.local.ViewHistory
import kotlinx.coroutines.glowplayer.first
import kotlinx.serialization.json.JsonElement

/**
 * What the signed-in account knows about a video the viewer opens. Every other build binds none, and then GlowPlayer's own
 * record is all there is.
 */
interface AccountWatch {
    /**
     * Where the viewer left [videoId] in YouTube's apps, when that is later than what GlowPlayer holds: [ownPositionMs],
     * written at [ownAtMs], which is null when GlowPlayer has no record of the video. Null keeps GlowPlayer's own.
     */
    suspend fun resumePositionMs(
        videoId: String,
        ownPositionMs: Long,
        ownAtMs: Long?,
    ): Long?

    /** The watch page of [videoId] as YouTube answered it, which holds the account's own rating of the video. */
    suspend fun onWatchPage(
        videoId: String,
        page: JsonElement,
    )
}

/** Where playback of [videoId] starts: GlowPlayer's own saved position, or the account's when that is the later watch. */
suspend fun ViewHistory.resumePosition(
    videoId: String,
    account: AccountWatch?,
): Long {
    val own = getPlaybackPosition(videoId).first()
    if (account == null) return own
    return account.resumePositionMs(videoId, own, playedAtMs(videoId, getVideoHistory(videoId).first()?.timestamp)) ?: own
}
