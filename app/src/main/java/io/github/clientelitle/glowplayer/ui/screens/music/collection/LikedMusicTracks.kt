package io.github.clientelitle.glowplayer.ui.screens.music.collection

import io.github.clientelitle.glowplayer.data.account.AccountListRead
import io.github.clientelitle.glowplayer.data.account.mergedCount
import io.github.clientelitle.glowplayer.data.account.withAccountItems
import io.github.clientelitle.glowplayer.data.local.LikedVideoInfo
import io.github.clientelitle.glowplayer.data.model.toMusicTrack
import io.github.clientelitle.glowplayer.data.music.model.MusicTrack
import io.github.clientelitle.glowplayer.data.music.model.PlaylistDetails
import io.github.clientelitle.glowplayer.data.music.model.toMusicTrack

/**
 * Liked songs in the order they were liked. A song also kept in the music favorites comes with the
 * album, artists and length saved there; any other is built from what its like recorded.
 */
internal fun likedMusicTracks(
    liked: List<LikedVideoInfo>,
    favorites: List<MusicTrack>,
): List<MusicTrack> {
    val saved = favorites.associateBy { it.videoId }
    return liked.map { saved[it.videoId] ?: it.toMusicTrack() }
}

/** Liked music as a collection: GlowPlayer's own likes, then the account's that GlowPlayer does not have. */
internal fun likedCollection(
    id: String,
    title: String,
    own: List<MusicTrack>,
    onAccount: AccountListRead,
): PlaylistDetails {
    val tracks = own.withAccountItems(onAccount.videos.map { it.toMusicTrack() }, MusicTrack::videoId)
    return PlaylistDetails(
        id = id,
        title = title,
        thumbnailUrl = tracks.firstOrNull()?.thumbnailUrl.orEmpty(),
        author = "",
        trackCount = mergedCount(tracks.size, onAccount),
        tracks = tracks,
        continuation = ACCOUNT_LIKES_CONTINUATION.takeIf { onAccount.hasMore },
    )
}
