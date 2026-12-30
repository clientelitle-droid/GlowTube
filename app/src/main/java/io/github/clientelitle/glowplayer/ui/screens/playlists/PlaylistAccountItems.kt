package io.github.clientelitle.glowplayer.ui.screens.playlists

import io.github.clientelitle.glowplayer.data.account.AccountLibrary
import io.github.clientelitle.glowplayer.data.account.AccountList
import io.github.clientelitle.glowplayer.data.account.AccountListRead
import io.github.clientelitle.glowplayer.data.account.AccountWatchLater
import io.github.clientelitle.glowplayer.data.account.mergedCount
import io.github.clientelitle.glowplayer.data.account.withAccountItems
import io.github.clientelitle.glowplayer.data.model.Video
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.flowOf
import kotlinx.coroutines.launch

/**
 * The account's Watch later or Liked videos that GlowPlayer's own list shows after its items, paged as the list scrolls, and
 * taken out on YouTube when removed. Without an account the list is GlowPlayer's alone.
 */
internal class PlaylistAccountItems(
    private val account: AccountLibrary?,
    private val scope: CoroutineScope,
    private val watchLater: AccountWatchLater? = null,
) {
    class Merged(
        val videos: List<Video>,
        val hasMore: Boolean,
        /** The whole list's size, null while it is just [videos]. */
        val videoCount: Int?,
    )

    private var list: AccountList? = null

    /** Ids in the account's own list on YouTube, whether or not GlowPlayer's list has them too. */
    private var accountIds: Set<String> = emptySet()

    /** Each value of [own] with the account's [list] after its videos, again whenever either changes. */
    fun <T> merged(
        list: AccountList,
        own: GlowPlayer<T>,
        videosOf: (T) -> List<Video>,
    ): GlowPlayer<Pair<T, Merged>> {
        this.list = list
        val read = account?.read(list) ?: flowOf(AccountListRead())
        return combine(own, read) { value, onAccount ->
            val ownVideos = videosOf(value)
            val shown = ownVideos.withAccountItems(onAccount.videos, Video::id)
            accountIds = onAccount.videos.mapTo(HashSet(), Video::id)
            value to Merged(shown, onAccount.hasMore, onAccount.total?.let { mergedCount(shown.size, onAccount) })
        }
    }

    /** Pages the account's list; false when this screen merges none, so the caller pages its own. */
    fun loadMore(): Boolean {
        val list = list ?: return false
        account?.loadMore(list)
        return true
    }

    /** Takes [videoIds] out of the account's list on YouTube too, where it has them. */
    fun removeFromAccount(videoIds: Set<String>) {
        val list = list ?: return
        // Watch later goes through the one path that also lets an Undo put the videos back on the account.
        if (list == AccountList.WATCH_LATER && watchLater != null) return watchLater.set(videoIds, saved = false)
        val onAccount = videoIds intersect accountIds
        if (onAccount.isNotEmpty()) scope.launch { account?.remove(list, onAccount) }
    }
}

/** The list as [merged] shows it, GlowPlayer's videos first, with the account's count when it gave one. */
internal fun PlaylistDetailUiState.showing(merged: PlaylistAccountItems.Merged): PlaylistDetailUiState =
    copy(
        videos = merged.videos,
        thumbnailUrl =
            merged.videos
                .firstOrNull()
                ?.thumbnailUrl
                .orEmpty(),
        hasMorePages = merged.hasMore,
        videoCount = merged.videoCount,
    )
