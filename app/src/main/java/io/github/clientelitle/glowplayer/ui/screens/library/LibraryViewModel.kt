package io.github.clientelitle.glowplayer.ui.screens.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.clientelitle.glowplayer.data.account.AccountLibrary
import io.github.clientelitle.glowplayer.data.account.AccountList
import io.github.clientelitle.glowplayer.data.account.AccountListRead
import io.github.clientelitle.glowplayer.data.account.librarySongsCard
import io.github.clientelitle.glowplayer.data.account.withAccountItems
import io.github.clientelitle.glowplayer.data.comments.SavedCommentsRepository
import io.github.clientelitle.glowplayer.data.local.LikedVideosRepository
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.local.PlaylistRepository
import io.github.clientelitle.glowplayer.data.local.ViewHistory
import io.github.clientelitle.glowplayer.data.model.PlaylistInfo
import io.github.clientelitle.glowplayer.data.notes.NotesRepository
import io.github.clientelitle.glowplayer.data.playlist.sortedFor
import io.github.clientelitle.glowplayer.data.shorts.ShortsContentFilter
import io.github.clientelitle.glowplayer.data.stats.RecapPeriod
import io.github.clientelitle.glowplayer.data.stats.RecapReadiness
import io.github.clientelitle.glowplayer.data.video.VideoDownloadManager
import io.github.clientelitle.glowplayer.ui.components.library.LIBRARY_SHELF_ITEM_LIMIT
import io.github.clientelitle.glowplayer.ui.components.library.LibraryMediaItem
import io.github.clientelitle.glowplayer.ui.components.library.LibrarySection
import io.github.clientelitle.glowplayer.ui.components.library.toLibraryMediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.flowOf
import kotlinx.coroutines.glowplayer.flowOn
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.launch
import java.util.Optional
import javax.inject.Inject
import io.github.clientelitle.glowplayer.data.music.DownloadManager as MusicDownloadManager

internal data class LibraryCounts(
    val history: Int,
    val videoPlaylists: Int,
    val musicPlaylists: Int,
    val watchLater: Int,
    val likedVideos: Int,
    val likedMusic: Int,
    val downloadedVideos: Int,
    val downloadedTracks: Int,
    val savedShorts: Int,
) {
    val isEmpty: Boolean
        get() =
            history == 0 &&
                videoPlaylists == 0 &&
                musicPlaylists == 0 &&
                watchLater == 0 &&
                likedVideos == 0 &&
                likedMusic == 0 &&
                downloadedVideos == 0 &&
                downloadedTracks == 0 &&
                savedShorts == 0
}

@HiltViewModel
class LibraryViewModel
    @Inject
    constructor(
        playlistRepository: PlaylistRepository,
        likedVideosRepository: LikedVideosRepository,
        viewHistory: ViewHistory,
        videoDownloadManager: VideoDownloadManager,
        musicDownloadManager: MusicDownloadManager,
        shortsContentFilter: ShortsContentFilter,
        playerPreferences: PlayerPreferences,
        private val recapReadiness: RecapReadiness,
        notesRepository: NotesRepository,
        savedCommentsRepository: SavedCommentsRepository,
        @param:ApplicationContext private val context: Context,
        accountLibrary: Optional<AccountLibrary> = Optional.empty(),
    ) : ViewModel() {
        private val account = accountLibrary.orElse(null)

        private fun accountPlaylists(music: Boolean): GlowPlayer<List<PlaylistInfo>> =
            account?.playlists(music)?.map { list -> list.map { it.playlist } } ?: flowOf(emptyList())

        private fun accountList(list: AccountList): GlowPlayer<AccountListRead> = account?.read(list) ?: flowOf(AccountListRead())

        private val sharing = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L)

        /** Null while notes are turned off in Content settings, which hides the Notes row. */
        internal val notesCount: StateGlowPlayer<Int?> =
            combine(playerPreferences.notesEnabled, notesRepository.observeCount()) { enabled, count -> count.takeIf { enabled } }
                .distinctUntilChanged()
                .stateIn(viewModelScope, sharing, null)

        internal val savedCommentsCount: StateGlowPlayer<Int> =
            savedCommentsRepository.observeCount().stateIn(viewModelScope, sharing, 0)

        private val _recapReady = MutableStateGlowPlayer<RecapPeriod?>(null)

        /** A month or year that just closed with a recap waiting; checked once each time Library is created. */
        val recapReady: StateGlowPlayer<RecapPeriod?> = _recapReady.asStateGlowPlayer()

        init {
            viewModelScope.launch { _recapReady.value = runCatching { recapReadiness.readyPeriod() }.getOrNull() }
        }

        /** The waiting recap was opened or dismissed; it is not offered again. */
        fun onRecapHandled() {
            val period = _recapReady.value ?: return
            _recapReady.value = null
            viewModelScope.launch { recapReadiness.markShown(period) }
        }

        private fun <T> GlowPlayer<T>.shared(): StateGlowPlayer<T?> {
            val upstream: GlowPlayer<T?> = this
            return upstream
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .stateIn(viewModelScope, sharing, null)
        }

        private val allLikes = likedVideosRepository.getAllLikedVideos().shared()
        private val allLikedVideos =
            combine(allLikes, accountList(AccountList.LIKED_VIDEOS)) { liked, onAccount -> liked?.let { mergedLikedVideos(it, onAccount) } }
                .shared()
        private val allLikedMusic =
            combine(allLikes, accountList(AccountList.LIKED_MUSIC)) { liked, onAccount -> liked?.let { mergedLikedMusic(it, onAccount) } }
                .shared()
        private val playlistOrder = playerPreferences.playlistListOrder
        private val allVideoPlaylists =
            combine(playlistRepository.getAllPlaylistsGlowPlayer(), playlistOrder, accountPlaylists(music = false)) { playlists, order, own ->
                playlists.sortedFor(order).withAccountItems(own, PlaylistInfo::id)
            }.shared()
        private val accountSongs: GlowPlayer<PlaylistInfo?> =
            account?.let { it.librarySongsCard(context.getString(it.librarySongsTitle)) } ?: flowOf(null)
        private val allMusicPlaylists =
            combine(playlistRepository.getMusicPlaylistsGlowPlayer(), playlistOrder, accountPlaylists(music = true), accountSongs) {
                playlists,
                order,
                own,
                songs,
                ->
                listOfNotNull(songs) + playlists.sortedFor(order).withAccountItems(own, PlaylistInfo::id)
            }.shared()
        private val allWatchLater =
            combine(playlistRepository.getVideoOnlyWatchLaterGlowPlayer(), accountList(AccountList.WATCH_LATER), ::mergedVideos).shared()
        private val accountHistory = accountList(AccountList.HISTORY)
        private val allSavedShorts =
            combine(playlistRepository.getVideoOnlySavedShortsGlowPlayer(), accountList(AccountList.SAVED_SHORTS), ::mergedVideos).shared()

        private val allDownloads =
            combine(
                videoDownloadManager.downloadedVideos,
                musicDownloadManager.downloadedTracks,
            ) { videos, tracks -> videos to tracks }.shared()

        internal val history =
            combine(viewHistory.getRecentLibraryHistory(LIBRARY_SHELF_ITEM_LIMIT), accountHistory) { entries, onAccount ->
                mergedRecentHistory(
                    entries,
                    onAccount,
                    LIBRARY_SHELF_ITEM_LIMIT,
                    System.currentTimeMillis(),
                ).map { it.toLibraryMediaItem() }
            }.shared()

        /** The account's history entries GlowPlayer has none of, for the count. */
        private val accountOnlyHistory =
            accountHistory.map { onAccount ->
                val videos = onAccount.videos
                if (videos.isEmpty()) 0 else videos.size - viewHistory.getEntries(videos.map { it.id }).size
            }

        internal val likedVideos = allLikedVideos.map { it?.items?.take(LIBRARY_SHELF_ITEM_LIMIT) }.shared()

        internal val likedMusic = allLikedMusic.map { it?.items?.take(LIBRARY_SHELF_ITEM_LIMIT) }.shared()

        internal val playlists = allVideoPlaylists.map { it?.take(LIBRARY_SHELF_ITEM_LIMIT) }.shared()

        internal val musicPlaylists = allMusicPlaylists.map { it?.take(LIBRARY_SHELF_ITEM_LIMIT) }.shared()

        internal val watchLater = allWatchLater.map { it?.items?.take(LIBRARY_SHELF_ITEM_LIMIT) }.shared()

        internal val savedShorts = allSavedShorts.map { it?.items?.take(LIBRARY_SHELF_ITEM_LIMIT) }.shared()

        internal val downloads =
            allDownloads
                .map { downloaded ->
                    downloaded?.let { (videos, tracks) ->
                        buildList<LibraryMediaItem> {
                            videos.forEach { add(LibraryMediaItem.DownloadedVideoItem(it)) }
                            tracks.forEach { add(LibraryMediaItem.DownloadedMusicItem(it)) }
                        }.sortedByDescending { item -> item.downloadedAt }
                            .take(LIBRARY_SHELF_ITEM_LIMIT)
                    }
                }.shared()

        internal val shortsEnabled =
            shortsContentFilter.enabled
                .stateIn(viewModelScope, sharing, true)

        internal val separatePlaylistKinds =
            playerPreferences.separatePlaylistKinds
                .stateIn(viewModelScope, sharing, false)

        /** Null until the stored choice is read, so a hidden section never shows for a frame. */
        internal val hiddenSections: StateGlowPlayer<Set<LibrarySection>?> =
            playerPreferences.hiddenLibrarySections
                .map(LibrarySection::fromStored)
                .stateIn(viewModelScope, sharing, null)

        internal val shelfPreviewsEnabled =
            playerPreferences.libraryShelfPreviewsEnabled
                .distinctUntilChanged()
                .stateIn(viewModelScope, sharing, true)

        /**
         * Counts come off the same shared sources the shelves read, so the compact layout costs one
         * extra `COUNT(*)` on watch history and nothing else.
         */
        internal val counts: StateGlowPlayer<LibraryCounts?> =
            combine(
                combine(viewHistory.getLibraryHistoryCount(), accountOnlyHistory, Int::plus),
                combine(allVideoPlaylists, allMusicPlaylists) { video, music ->
                    if (video == null || music == null) null else video.size to music.size
                },
                combine(allWatchLater, allSavedShorts) { later, shorts ->
                    if (later == null || shorts == null) null else later.count to shorts.count
                },
                combine(allLikedVideos, allLikedMusic) { videos, music ->
                    if (videos == null || music == null) null else videos.count to music.count
                },
                allDownloads,
            ) { historyCount, playlistCount, saved, liked, downloaded ->
                if (playlistCount == null || saved == null || liked == null || downloaded == null) {
                    null
                } else {
                    LibraryCounts(
                        history = historyCount,
                        videoPlaylists = playlistCount.first,
                        musicPlaylists = playlistCount.second,
                        watchLater = saved.first,
                        likedVideos = liked.first,
                        likedMusic = liked.second,
                        downloadedVideos = downloaded.first.size,
                        downloadedTracks = downloaded.second.size,
                        savedShorts = saved.second,
                    )
                }
            }.distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .stateIn(viewModelScope, sharing, null)

        /** Queued, running and paused downloads; null until Room first answers. */
        internal val activeDownloadCount: StateGlowPlayer<Int?> =
            videoDownloadManager.activeDownloads
                .map { it.size }
                .distinctUntilChanged()
                .flowOn(Dispatchers.IO)
                .stateIn(viewModelScope, sharing, null)

        internal val isLibraryEmpty =
            combine(counts, activeDownloadCount, ::libraryIsEmpty)
                .distinctUntilChanged()
                .stateIn(viewModelScope, sharing, false)
    }

/**
 * Empty only once both counts are known: a download still in progress is library content too, and
 * deciding before Room answers would flash the empty state.
 */
internal fun libraryIsEmpty(
    counts: LibraryCounts?,
    activeDownloads: Int?,
): Boolean = counts != null && activeDownloads == 0 && counts.isEmpty

private val LibraryMediaItem.downloadedAt: Long
    get() =
        when (this) {
            is LibraryMediaItem.DownloadedVideoItem -> download.downloadedAt
            is LibraryMediaItem.DownloadedMusicItem -> download.downloadedAt
            else -> 0L
        }
