package io.github.clientelitle.glowplayer.ui.screens.music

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
import io.github.clientelitle.glowplayer.data.local.LikedVideosRepository
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.local.PlaylistRepository
import io.github.clientelitle.glowplayer.data.local.SubscriptionRepository
import io.github.clientelitle.glowplayer.data.model.PlaylistInfo
import io.github.clientelitle.glowplayer.data.music.model.ArtistDetails
import io.github.clientelitle.glowplayer.data.music.model.MusicPlaylist
import io.github.clientelitle.glowplayer.data.music.model.MusicTrack
import io.github.clientelitle.glowplayer.data.music.podcast.ContinueEpisode
import io.github.clientelitle.glowplayer.data.music.podcast.MusicPodcastLibrary
import io.github.clientelitle.glowplayer.data.music.similarity.SimilarDiscovery
import io.github.clientelitle.glowplayer.data.playlist.sortedFor
import io.github.clientelitle.glowplayer.ui.components.music.section.MusicHomeShelf
import io.github.clientelitle.glowplayer.ui.components.music.section.likedMusicCard
import kotlinx.coroutines.Job
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.flowOf
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.launch
import java.util.Optional
import javax.inject.Inject

private const val SHELF_LIMIT = 20

/**
 * The viewer's own corner of the music home: their liked songs and music playlists in the playlists page's order,
 * the music channels they subscribe to, newest first, the sections they chose to hide, and the
 * discovery shelf of songs similar to what they play. Only that shelf touches the network, and only once shown.
 */
@HiltViewModel
class MusicHomeLibraryViewModel
    @Inject
    constructor(
        playlistRepository: PlaylistRepository,
        likedVideosRepository: LikedVideosRepository,
        subscriptionRepository: SubscriptionRepository,
        preferences: PlayerPreferences,
        private val similarDiscovery: SimilarDiscovery,
        podcastLibrary: MusicPodcastLibrary,
        @param:ApplicationContext private val context: Context,
        accountLibrary: Optional<AccountLibrary> = Optional.empty(),
    ) : ViewModel() {
        private val sharing = SharingStarted.WhileSubscribed(5_000)
        private val account = accountLibrary.orElse(null)

        private val accountPlaylists: GlowPlayer<List<PlaylistInfo>> =
            account?.playlists(music = true)?.map { list -> list.map { it.playlist } } ?: flowOf(emptyList())

        /** The account's YouTube Music library songs, shown beside Liked music; null without an account or songs. */
        val librarySongs: StateGlowPlayer<MusicPlaylist?> =
            (account?.let { it.librarySongsCard(context.getString(it.librarySongsTitle)) } ?: flowOf(null))
                .map { card ->
                    card?.let { MusicPlaylist(id = it.id, title = it.name, thumbnailUrl = it.thumbnailUrl, trackCount = it.videoCount) }
                }.stateIn(viewModelScope, sharing, null)

        private val accountLikedMusic: GlowPlayer<AccountListRead> = account?.read(AccountList.LIKED_MUSIC) ?: flowOf(AccountListRead())

        /** Saved podcasts, then every other music playlist: a show has its shelf behind the Podcasts chip. */
        private val saved: StateGlowPlayer<Pair<List<MusicPlaylist>, List<MusicPlaylist>>> =
            combine(
                playlistRepository.getMusicPlaylistsGlowPlayer(),
                preferences.playlistListOrder,
                accountPlaylists,
                podcastLibrary.shows,
            ) { playlists, order, own, shows ->
                playlists.sortedFor(order).withAccountItems(own, PlaylistInfo::id).partition { it.id in shows }.let { (podcasts, others) ->
                    podcasts.map { it.toShelfPlaylist() } to others.take(SHELF_LIMIT).map { it.toShelfPlaylist() }
                }
            }.stateIn(viewModelScope, sharing, emptyList<MusicPlaylist>() to emptyList())

        val podcasts: StateGlowPlayer<List<MusicPlaylist>> = saved.map { it.first }.stateIn(viewModelScope, sharing, emptyList())

        val playlists: StateGlowPlayer<List<MusicPlaylist>> = saved.map { it.second }.stateIn(viewModelScope, sharing, emptyList())

        val continueEpisodes: StateGlowPlayer<List<ContinueEpisode>> =
            podcastLibrary.continueListening.stateIn(viewModelScope, sharing, emptyList())

        val likedMusic: StateGlowPlayer<MusicPlaylist?> =
            combine(likedVideosRepository.getLikedMusicGlowPlayer(), accountLikedMusic, ::likedMusicCard)
                .distinctUntilChanged()
                .stateIn(viewModelScope, sharing, null)

        val subscriptions: StateGlowPlayer<List<ArtistDetails>> =
            subscriptionRepository
                .getAllSubscriptions()
                .map { subscriptions ->
                    subscriptions
                        .filter { it.isMusic }
                        .sortedByDescending { it.subscribedAt }
                        .map {
                            ArtistDetails(
                                name = it.channelName,
                                channelId = it.channelId,
                                thumbnailUrl = it.channelThumbnail,
                                subscriberCount = 0L,
                            )
                        }
                }.stateIn(viewModelScope, sharing, emptyList())

        private val _discovery = MutableStateGlowPlayer<List<MusicTrack>>(emptyList())
        val discovery: StateGlowPlayer<List<MusicTrack>> = _discovery.asStateGlowPlayer()
        private var discoveryJob: Job? = null

        /** Called when the shelf comes into view; the discovery service keeps its result while the seeds hold. */
        fun loadDiscovery() {
            if (discoveryJob?.isActive == true) return
            discoveryJob =
                viewModelScope.launch { _discovery.value = runCatching { similarDiscovery.tracks() }.getOrDefault(_discovery.value) }
        }

        val hiddenShelves: StateGlowPlayer<Set<MusicHomeShelf>> =
            preferences.hiddenMusicHomeShelves
                .map(MusicHomeShelf::fromStored)
                .stateIn(viewModelScope, sharing, emptySet())
    }

private fun PlaylistInfo.toShelfPlaylist() = MusicPlaylist(id = id, title = name, thumbnailUrl = thumbnailUrl, trackCount = videoCount)
