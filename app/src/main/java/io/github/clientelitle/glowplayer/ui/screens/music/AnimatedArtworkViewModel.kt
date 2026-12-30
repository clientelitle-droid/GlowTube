package io.github.clientelitle.glowplayer.ui.screens.music

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.music.artwork.AnimatedArtworkRepository
import io.github.clientelitle.glowplayer.data.music.artwork.ArtworkChoice
import io.github.clientelitle.glowplayer.data.music.artwork.ArtworkChoiceStore
import io.github.clientelitle.glowplayer.data.music.artwork.ArtworkLoopQuality
import io.github.clientelitle.glowplayer.data.music.artwork.ArtworkSource
import io.github.clientelitle.glowplayer.data.music.artwork.ArtworkSourceOrder
import io.github.clientelitle.glowplayer.data.music.artwork.LoadedLoop
import io.github.clientelitle.glowplayer.data.music.artwork.MusicVideoArtworkOptions
import io.github.clientelitle.glowplayer.data.music.artwork.enabledSources
import io.github.clientelitle.glowplayer.data.music.model.MusicTrack
import io.github.clientelitle.glowplayer.di.MusicCache
import io.github.clientelitle.glowplayer.network.ProxyAwareClient
import io.github.clientelitle.glowplayer.player.cache.StreamIdentityCacheKeyFactory
import io.github.clientelitle.glowplayer.player.datasource.YouTubeHttpDataSource
import io.github.clientelitle.glowplayer.utils.NetworkState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.first
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The music player's animated artwork: the loop of the playing song's album, looked up only when
 * the open player asks for it and only once per album. The loop's segments go through the music
 * cache, so replaying a loop does not download it again. A lookup that fails is tried again twice
 * while the song stays on screen, since the service often answers 503 well under its rate limit.
 */
@HiltViewModel
@androidx.annotation.OptIn(UnstableApi::class)
class AnimatedArtworkViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val repository: AnimatedArtworkRepository,
        private val preferences: PlayerPreferences,
        private val choices: ArtworkChoiceStore,
        @MusicCache musicCache: SimpleCache,
    ) : ViewModel() {
        val isEnabled: StateGlowPlayer<Boolean> =
            preferences.animatedArtwork.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

        /** The sources to ask, in the listener's order. */
        val sources: StateGlowPlayer<List<ArtworkSource>> =
            preferences.animatedArtworkSources
                .map { it.enabledSources }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ArtworkSourceOrder.Default.enabledSources)

        val musicVideoOptions: StateGlowPlayer<MusicVideoArtworkOptions> =
            preferences.musicVideoArtworkOptions.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                MusicVideoArtworkOptions(),
            )

        val quality: StateGlowPlayer<ArtworkLoopQuality> =
            preferences.animatedArtworkQuality.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                ArtworkLoopQuality.AUTO,
            )

        private val loaded = MutableStateGlowPlayer<LoadedLoop?>(null)

        /** The loops of the song last [load]ed, or null while there are none to show. */
        internal val loop: StateGlowPlayer<LoadedLoop?> = loaded.asStateGlowPlayer()

        private val _nothingFoundFor = MutableStateGlowPlayer<String?>(null)

        /** The song whose lookup last finished with no loop, so its menu can say so. */
        val nothingFoundFor: StateGlowPlayer<String?> = _nothingFoundFor.asStateGlowPlayer()

        val dataSourceFactory: DataSource.Factory =
            CacheDataSource
                .Factory()
                .setCache(musicCache)
                .setUpstreamDataSourceFactory(OkHttpDataSource.Factory(ProxyAwareClient().get()))
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        /**
         * A music video's clips come from `googlevideo`, which wants the headers of the client that
         * minted the URL, and are kept in the music cache under the stream's identity, not its URL.
         */
        val musicVideoDataSourceFactory: DataSource.Factory by lazy {
            CacheDataSource
                .Factory()
                .setCache(musicCache)
                .setCacheKeyFactory(StreamIdentityCacheKeyFactory)
                .setUpstreamDataSourceFactory(DefaultDataSource.Factory(context, YouTubeHttpDataSource.Factory()))
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        }

        private var loadedTrack: MusicTrack? = null

        /** The song last asked for, still known after its lookup failed. */
        private var lastTrack: MusicTrack? = null
        private var loadedSources: List<ArtworkSource>? = null
        private var loadedMusicVideo = MusicVideoArtworkOptions()
        private var lookup: Job? = null
        private var replayedVideoId: String? = null
        private var reResolvedVideoId: String? = null

        fun load(
            track: MusicTrack,
            sources: List<ArtworkSource>,
            musicVideo: MusicVideoArtworkOptions = MusicVideoArtworkOptions(),
        ) {
            if (track == loadedTrack && sources == loadedSources && musicVideo == loadedMusicVideo) return
            if (track.videoId != loadedTrack?.videoId) reResolvedVideoId = null
            loadedTrack = track
            lastTrack = track
            loadedSources = sources
            loadedMusicVideo = musicVideo
            replayedVideoId = null
            lookup?.cancel()
            loaded.value = null
            _nothingFoundFor.value = null
            lookup =
                viewModelScope.launch {
                    val choice = choices.choiceFor(track.videoId).first()
                    var failure: Exception? = null
                    for (waitMs in ATTEMPT_WAITS_MS) {
                        delay(waitMs)
                        if (!mayLookUp()) break
                        try {
                            val found = repository.loopFor(track, sources, musicVideo, choice)
                            if (found == null) Log.w(TAG, "No $sources loop for ${track.videoId}")
                            loaded.value = found?.let { LoadedLoop(track.videoId, it) }
                            if (found == null) _nothingFoundFor.value = track.videoId
                            return@launch
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            failure = e
                        }
                    }
                    failure?.let { Log.w(TAG, "$sources lookup for ${track.videoId} failed: ${it.message}") }
                    forgetLoaded()
                }
        }

        fun choiceFor(songId: String): GlowPlayer<ArtworkChoice?> = choices.choiceFor(songId)

        /** Sets [track]'s own artwork choice, or clears it with null, and shows the result while the song still plays. */
        fun choose(
            track: MusicTrack,
            choice: ArtworkChoice?,
        ) {
            viewModelScope.launch {
                choices.choose(track.videoId, choice)
                val playing = lastTrack?.takeIf { it.videoId == track.videoId } ?: return@launch
                forgetLoaded()
                load(playing, sources.value, musicVideoOptions.value)
            }
        }

        /** The song left the screen: an unfinished lookup stops, and starts over when it shows again. */
        fun stopLookup() {
            if (lookup?.isActive != true) return
            lookup?.cancel()
            forgetLoaded()
        }

        /** The player row's button: the same setting as in Settings, with a word when Wi-Fi only keeps it still. */
        fun toggleFromPlayer() {
            viewModelScope.launch {
                val turnOn = !preferences.animatedArtwork.first()
                if (turnOn && loaded.value == null) {
                    // The button is the way to ask again about a song that showed no loop, kept miss or not (#2816).
                    loadedTrack?.let { repository.forget(it, choices.choiceFor(it.videoId).first()) }
                    forgetLoaded()
                }
                preferences.setAnimatedArtwork(turnOn)
                if (turnOn && preferences.animatedArtworkWifiOnly.first() && !NetworkState.isOnWifi(context)) {
                    Toast.makeText(context, R.string.animated_artwork_wifi_only_toast, Toast.LENGTH_SHORT).show()
                }
            }
        }

        private suspend fun mayLookUp(): Boolean =
            preferences.animatedArtwork.first() &&
                (!preferences.animatedArtworkWifiOnly.first() || NetworkState.isOnWifi(context))

        /**
         * A loop that would not play is dropped, so it is asked about again next time. One that
         * failed on the network gets one more go first: a loop is a few megabytes on a slow link.
         */
        fun onLoopFailed(errorCode: Int) {
            val track = loadedTrack ?: return
            val failed = loaded.value ?: return
            loaded.value = null
            // A music video's URL lasts hours, not days: one that stops playing is resolved once more.
            if (failed.isMusicVideo && reResolvedVideoId != track.videoId) {
                reResolvedVideoId = track.videoId
                val sources = loadedSources ?: return
                val musicVideo = loadedMusicVideo
                viewModelScope.launch {
                    repository.forgetMusicVideoStream(track)
                    forgetLoaded()
                    load(track, sources, musicVideo)
                }
                return
            }
            if (errorCode in NETWORK_ERRORS && replayedVideoId != track.videoId) {
                replayedVideoId = track.videoId
                lookup?.cancel()
                lookup =
                    viewModelScope.launch {
                        delay(REPLAY_WAIT_MS)
                        loaded.value = failed
                    }
                return
            }
            Log.w(TAG, "Loop for ${track.videoId} would not play: ${PlaybackException.getErrorCodeName(errorCode)}")
            viewModelScope.launch { repository.forget(track, choices.choiceFor(track.videoId).first()) }
        }

        // Nothing was decided for this song, so asking again later is allowed.
        private fun forgetLoaded() {
            loadedTrack = null
            loadedSources = null
        }

        private companion object {
            const val TAG = "AnimatedArtwork"
            const val STOP_TIMEOUT_MS = 5_000L
            const val REPLAY_WAIT_MS = 10_000L

            /** A dropped or slow connection; a loop link the server refuses or no longer has is not tried again. */
            val NETWORK_ERRORS =
                setOf(
                    PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                )

            /** Tried at once, then 20 s and 60 s after the first failure. */
            val ATTEMPT_WAITS_MS = listOf(0L, 20_000L, 40_000L)
        }
    }
