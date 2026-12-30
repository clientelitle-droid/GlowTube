package io.github.clientelitle.glowplayer.ui.screens.library

import io.github.clientelitle.glowplayer.data.account.AccountListRead
import io.github.clientelitle.glowplayer.data.account.mergedCount
import io.github.clientelitle.glowplayer.data.account.withAccountHistory
import io.github.clientelitle.glowplayer.data.account.withAccountItems
import io.github.clientelitle.glowplayer.data.local.LikedVideoInfo
import io.github.clientelitle.glowplayer.data.local.VideoHistoryEntry
import io.github.clientelitle.glowplayer.data.model.Video
import io.github.clientelitle.glowplayer.data.model.toVideo
import io.github.clientelitle.glowplayer.data.music.model.toMusicTrack
import io.github.clientelitle.glowplayer.ui.components.library.LibraryMediaItem
import io.github.clientelitle.glowplayer.ui.components.library.toLibraryMediaItem

/** One Library list with the account's items after GlowPlayer's own, and the whole list's length for its count. */
internal data class LibraryList<T>(
    val items: List<T>,
    val count: Int,
)

internal fun mergedVideos(
    own: List<Video>,
    account: AccountListRead,
): LibraryList<Video> {
    val merged = own.withAccountItems(account.videos, Video::id)
    return LibraryList(merged, mergedCount(merged.size, account))
}

internal fun mergedLikedVideos(
    liked: List<LikedVideoInfo>,
    account: AccountListRead,
): LibraryList<Video> = mergedVideos(liked.filterNot { it.isMusic }.map { it.toVideo() }, account)

internal fun mergedLikedMusic(
    liked: List<LikedVideoInfo>,
    account: AccountListRead,
): LibraryList<LibraryMediaItem> {
    val own = liked.filter { it.isMusic }.map { it.toLibraryMediaItem() }
    val merged = own.withAccountItems(account.videos.map { LibraryMediaItem.MusicItem(it.toMusicTrack()) }, LibraryMediaItem::key)
    return LibraryList(merged, mergedCount(merged.size, account))
}

/** GlowPlayer's recent history with the account's, newest first, as the Library shelf shows it. */
internal fun mergedRecentHistory(
    recent: List<VideoHistoryEntry>,
    account: AccountListRead,
    limit: Int,
    nowMs: Long,
): List<VideoHistoryEntry> {
    if (account.videos.isEmpty()) return recent
    return withAccountHistory(recent, account.videos, nowMs, account.days, positions = account.positions)
        .sortedByDescending { it.timestamp }
        .take(limit)
}
