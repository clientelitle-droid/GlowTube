package io.github.clientelitle.glowplayer.data.account

import androidx.annotation.StringRes
import io.github.clientelitle.glowplayer.data.model.PlaylistInfo
import io.github.clientelitle.glowplayer.data.model.Video
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.flowOf
import kotlinx.coroutines.glowplayer.map
import java.time.LocalDate

/** One of the account's lists on YouTube that GlowPlayer shows inside its own list of the same name. */
enum class AccountList {
    WATCH_LATER,
    LIKED_VIDEOS,
    LIKED_MUSIC,
    HISTORY,
    SAVED_SHORTS,

    /** Songs added to the account's YouTube Music library, apart from its likes. */
    LIBRARY_SONGS,
}

/** The music collection id GlowPlayer opens the account's [AccountList.LIBRARY_SONGS] under. */
const val ACCOUNT_LIBRARY_SONGS_ID = "FEmusic_liked_videos"

/** One of the account's YouTube playlists, as GlowPlayer's playlist screens list it. */
data class AccountLibraryPlaylist(
    val playlist: PlaylistInfo,
    /** Made by the account, rather than saved from another channel. */
    val isOwn: Boolean,
)

/** One of the account's lists as read so far. */
data class AccountListRead(
    val videos: List<Video> = emptyList(),
    /** YouTube's own count, unavailable videos included; null when it does not give one. */
    val total: Int? = null,
    val hasMore: Boolean = false,
    /** History only: the day YouTube lists each video under, by video id, where it named one. */
    val days: Map<String, LocalDate> = emptyMap(),
    /** GlowPlayer's own list already holds all of this one, the part not read yet too. */
    val heldByGlowPlayer: Boolean = false,
    /** History only: how far into each video the account is, in milliseconds, where YouTube says. */
    val positions: Map<String, Long> = emptyMap(),
)

/**
 * The signed-in account's YouTube library, shown inside GlowPlayer's own library screens. Builds without sign-in bind none,
 * and while nobody is signed in every flow is empty, so the screens show only GlowPlayer's own library.
 */
interface AccountLibrary {
    /** The name GlowPlayer shows the account's [AccountList.LIBRARY_SONGS] under. */
    @get:StringRes
    val librarySongsTitle: Int get() = 0

    /** The account's YouTube playlists, or with [music] its YouTube Music library's; read when first collected. */
    fun playlists(music: Boolean): GlowPlayer<List<AccountLibraryPlaylist>>

    /** One of the account's lists, newest first, from its first page; [loadMore] adds the next. */
    fun read(list: AccountList): GlowPlayer<AccountListRead>

    /** The videos of [read] alone. */
    fun videos(list: AccountList): GlowPlayer<List<Video>> = read(list).map { it.videos }.distinctUntilChanged()

    /** Reads the next page of [list], when there is one and none is on its way. */
    fun loadMore(list: AccountList)

    /** Takes [videoIds] out of [list] on YouTube; for the liked lists that unlikes them. */
    suspend fun remove(
        list: AccountList,
        videoIds: Set<String>,
    )

    /** Takes one watch out of the account's history: a song out of YouTube Music's, anything else out of YouTube's. */
    suspend fun removeFromHistory(
        videoId: String,
        isMusic: Boolean,
    )

    /** Whether the account's YouTube history is paused; null when nobody is signed in or YouTube has not said. */
    val historyPaused: GlowPlayer<Boolean?> get() = flowOf(null)

    /** Pauses the account's YouTube history, or resumes it; false when YouTube refused. */
    suspend fun setHistoryPaused(paused: Boolean): Boolean = false

    /** Deletes the account's whole YouTube history; false when YouTube refused. */
    suspend fun clearHistory(): Boolean = false
}

/** GlowPlayer's own items, then the account's that GlowPlayer does not already have, in the account's order. */
fun <T> List<T>.withAccountItems(
    account: List<T>,
    id: (T) -> String,
): List<T> {
    if (account.isEmpty()) return this
    val own = mapTo(HashSet(), id)
    return this + account.filterNot { id(it) in own }
}

/**
 * The size of a list merged with [withAccountItems], counting the [account]'s videos not read yet. YouTube's count
 * includes videos it no longer shows, so this can be a little high.
 */
fun mergedCount(
    mergedSize: Int,
    account: AccountListRead,
): Int = if (account.heldByGlowPlayer) mergedSize else mergedSize + ((account.total ?: 0) - account.videos.size).coerceAtLeast(0)

/** The account's library songs as one card for GlowPlayer's music playlist lists, named [title]; null while it has none. */
fun AccountLibrary.librarySongsCard(title: String): GlowPlayer<PlaylistInfo?> =
    read(AccountList.LIBRARY_SONGS)
        .map { read ->
            read.videos.firstOrNull()?.let { first ->
                PlaylistInfo(
                    id = ACCOUNT_LIBRARY_SONGS_ID,
                    name = title,
                    description = "",
                    videoCount = mergedCount(read.videos.size, read),
                    thumbnailUrl = first.thumbnailUrl,
                    isPrivate = false,
                    createdAt = 0L,
                )
            }
        }.distinctUntilChanged()
