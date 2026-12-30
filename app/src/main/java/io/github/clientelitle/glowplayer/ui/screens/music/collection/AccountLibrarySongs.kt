package io.github.clientelitle.glowplayer.ui.screens.music.collection

import android.content.Context
import io.github.clientelitle.glowplayer.data.account.ACCOUNT_LIBRARY_SONGS_ID
import io.github.clientelitle.glowplayer.data.account.AccountLibrary
import io.github.clientelitle.glowplayer.data.account.AccountList
import io.github.clientelitle.glowplayer.data.account.mergedCount
import io.github.clientelitle.glowplayer.data.music.model.PlaylistDetails
import io.github.clientelitle.glowplayer.data.music.model.toMusicTrack
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.update

/** The token the Songs page uses for "read the account's next page" rather than a YouTube Music continuation. */
internal const val ACCOUNT_SONGS_CONTINUATION = "account-library-songs"
internal const val ACCOUNT_LIKES_CONTINUATION = "account-likes"

private const val LIKED_MUSIC_PLAYLIST_ID = "LM"

/** Liked music and the library's songs: their next page is the account's, which its library reads. */
internal val PlaylistDetails.isReadByAccount: Boolean
    get() = continuation == ACCOUNT_LIKES_CONTINUATION || continuation == ACCOUNT_SONGS_CONTINUATION

/** The YouTube playlist that names all these songs in one request; null for the library's songs, which are not one. */
internal val PlaylistDetails.songListId: String?
    get() =
        when (continuation) {
            ACCOUNT_LIKES_CONTINUATION -> LIKED_MUSIC_PLAYLIST_ID
            ACCOUNT_SONGS_CONTINUATION -> null
            else -> id.removePrefix("VL")
        }

/** The songs in the signed-in account's YouTube Music library as a live collection, growing as it scrolls. */
internal fun AccountLibrary.librarySongs(title: String): GlowPlayer<PlaylistDetails> =
    read(AccountList.LIBRARY_SONGS).map { read ->
        val tracks = read.videos.map { it.toMusicTrack() }
        PlaylistDetails(
            id = ACCOUNT_LIBRARY_SONGS_ID,
            title = title,
            thumbnailUrl = tracks.firstOrNull()?.thumbnailUrl.orEmpty(),
            author = "",
            trackCount = mergedCount(tracks.size, read),
            tracks = tracks,
            continuation = ACCOUNT_SONGS_CONTINUATION.takeIf { read.hasMore },
        )
    }

/** Shows the account's library songs on the Songs page, live, until the page closes. */
internal suspend fun AccountLibrary.observeLibrarySongs(
    context: Context,
    state: MutableStateGlowPlayer<MusicCollectionUiState>,
) = librarySongs(context.getString(librarySongsTitle)).collect { details ->
    state.update { it.copy(kind = MusicCollectionKind.PLAYLIST, details = details, isLoading = false) }
}
