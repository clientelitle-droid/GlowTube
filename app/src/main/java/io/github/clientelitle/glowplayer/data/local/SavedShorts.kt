package io.github.clientelitle.glowplayer.data.local

import io.github.clientelitle.glowplayer.data.account.AccountLibrary
import io.github.clientelitle.glowplayer.data.account.AccountList
import io.github.clientelitle.glowplayer.data.account.AccountListRead
import io.github.clientelitle.glowplayer.data.account.withAccountItems
import io.github.clientelitle.glowplayer.data.local.entity.PlaylistVideoCrossRef
import io.github.clientelitle.glowplayer.data.model.Video
import io.github.clientelitle.glowplayer.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.first
import kotlinx.coroutines.glowplayer.flowOf
import kotlinx.coroutines.launch
import java.util.Optional
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Saved Shorts as every screen shows them: GlowPlayer's own, then the signed-in account's others. A Short taken out leaves
 * both. One saved here stays in GlowPlayer: YouTube lets only its own Android app save a Short, and gives the web no way to.
 */
@Singleton
class SavedShorts
    @Inject
    constructor(
        private val playlists: PlaylistRepository,
        accountLibrary: Optional<AccountLibrary>,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        private val library = accountLibrary.orElse(null)

        val videos: GlowPlayer<List<Video>> =
            combine(playlists.getSavedShortsGlowPlayer(), library?.read(AccountList.SAVED_SHORTS) ?: flowOf(AccountListRead())) { own, account ->
                own.withAccountItems(account.videos, Video::id)
            }

        fun loadMore() = library?.loadMore(AccountList.SAVED_SHORTS)

        /** Saves [video] unless it is saved already, and then takes it out; returns whether it is saved afterwards. */
        suspend fun toggle(video: Video): Boolean {
            if (videos.first().any { it.id == video.id }) {
                remove(video.id)
                return false
            }
            playlists.addToSavedShorts(video)
            return true
        }

        /** Takes [videoId] out; returns what left GlowPlayer's own list, for an Undo, or null when nothing was saved to take out. */
        suspend fun remove(videoId: String): List<PlaylistVideoCrossRef>? {
            val removed = playlists.takeVideosFromPlaylist(PlaylistRepository.SAVED_SHORTS_ID, setOf(videoId))
            library?.let { scope.launch { it.remove(AccountList.SAVED_SHORTS, setOf(videoId)) } }
            return removed.takeIf { it.isNotEmpty() || library != null }
        }
    }
