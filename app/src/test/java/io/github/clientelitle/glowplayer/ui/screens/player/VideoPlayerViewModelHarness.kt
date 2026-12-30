package io.github.clientelitle.glowplayer.ui.screens.player

import android.content.Context
import io.github.clientelitle.glowplayer.data.comments.CommentsPageResult
import io.github.clientelitle.glowplayer.data.engagement.VideoEngagementSignals
import io.github.clientelitle.glowplayer.data.engagement.VideoEngagementUseCase
import io.github.clientelitle.glowplayer.data.local.ChannelSubscription
import io.github.clientelitle.glowplayer.data.local.HomeFeedCacheRepository
import io.github.clientelitle.glowplayer.data.local.LikedVideosRepository
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.local.PlaylistRepository
import io.github.clientelitle.glowplayer.data.local.SubscriptionRepository
import io.github.clientelitle.glowplayer.data.local.VideoQuality
import io.github.clientelitle.glowplayer.data.local.ViewHistory
import io.github.clientelitle.glowplayer.data.local.entity.WatchHistoryEntity
import io.github.clientelitle.glowplayer.data.localmedia.LocalSubtitles
import io.github.clientelitle.glowplayer.data.model.Video
import io.github.clientelitle.glowplayer.data.music.model.MusicTrack
import io.github.clientelitle.glowplayer.data.recommendation.GlowPlayerNeuroEngine
import io.github.clientelitle.glowplayer.data.repository.LiveChatRepository
import io.github.clientelitle.glowplayer.data.repository.SponsorBlockRepository
import io.github.clientelitle.glowplayer.data.repository.YouTubeRepository
import io.github.clientelitle.glowplayer.data.transcript.TranscriptRepository
import io.github.clientelitle.glowplayer.data.video.AutoDownloadTrigger
import io.github.clientelitle.glowplayer.data.video.OfflineSubtitleStore
import io.github.clientelitle.glowplayer.data.video.VideoDownloadManager
import io.github.clientelitle.glowplayer.innertube.YouTube
import io.github.clientelitle.glowplayer.player.EnhancedMusicPlayerManager
import io.github.clientelitle.glowplayer.player.EnhancedPlayerManager
import io.github.clientelitle.glowplayer.player.GlobalPlayerState
import io.github.clientelitle.glowplayer.player.LifecyclePlaybackSettings
import io.github.clientelitle.glowplayer.player.error.PlayerDiagnostics
import io.github.clientelitle.glowplayer.player.state.EnhancedPlayerState
import io.github.clientelitle.glowplayer.player.stream.CaptionTrackResolver
import io.github.clientelitle.glowplayer.player.stream.InnerTubeVideoStreamExtractor
import io.github.clientelitle.glowplayer.player.stream.PlaybackLoadResolver
import io.github.clientelitle.glowplayer.player.stream.UpcomingPremiereProbe
import io.github.clientelitle.glowplayer.utils.NetworkState
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.glowplayer.MutableSharedGlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.flowOf
import kotlinx.coroutines.test.TestDispatcher

/**
 * Characterisation harness for [VideoPlayerViewModel]: every constructor dependency is a relaxed
 * mock, every static object the ViewModel reaches is a mockk object spy, and every flow the init
 * block collects is backed by a real [MutableStateGlowPlayer]/[MutableSharedGlowPlayer] so tests can drive it.
 *
 * The defaults describe a healthy, online, empty device: no downloads, no restored session, no
 * music playing, RYD disabled, Auto quality. Individual tests override what they need.
 */
internal class VideoPlayerViewModelHarness(
    private val testDispatcher: TestDispatcher,
) {
    val context: Context = mockk(relaxed = true)
    val repository: YouTubeRepository = mockk(relaxed = true)
    val transcriptRepository: TranscriptRepository = mockk(relaxed = true)
    val viewHistory: ViewHistory = mockk(relaxed = true)
    val subscriptionRepository: SubscriptionRepository = mockk(relaxed = true)
    val likedVideosRepository: LikedVideosRepository = mockk(relaxed = true)
    val playlistRepository: PlaylistRepository = mockk(relaxed = true)
    val playerPreferences: PlayerPreferences = mockk(relaxed = true)
    val autoDownload: AutoDownloadTrigger = mockk(relaxed = true)
    val videoDownloadManager: VideoDownloadManager = mockk(relaxed = true)
    val offlineSubtitleStore: OfflineSubtitleStore = mockk(relaxed = true)
    val localSubtitles: LocalSubtitles = mockk(relaxed = true)
    val sponsorBlockRepository: SponsorBlockRepository = mockk(relaxed = true)
    val liveChatRepository: LiveChatRepository = mockk(relaxed = true)
    val homeFeedCacheRepository: HomeFeedCacheRepository = mockk(relaxed = true)
    val playerManager: EnhancedPlayerManager = mockk(relaxed = true)
    var startVideosPaused = false
    var openVideosFullscreen = false
    val videoStats: io.github.clientelitle.glowplayer.data.stats.VideoStatsRecorder = mockk(relaxed = true)

    /**
     * The real use case over the mocked repositories: every engagement assertion in the suite is
     * written against [subscriptionRepository]/[likedVideosRepository], so the seam under test
     * stays the repository call, not the use case.
     */
    val engagement: VideoEngagementUseCase by lazy {
        VideoEngagementUseCase(
            subscriptionRepository = subscriptionRepository,
            likedVideosRepository = likedVideosRepository,
            signals = VideoEngagementSignals(context, repository),
            videoStats = videoStats,
            localMedia = mockk(relaxed = true),
        )
    }

    val playerState = MutableStateGlowPlayer(EnhancedPlayerState())
    val playbackAbandonedEvent = MutableSharedGlowPlayer<Unit>(extraBufferCapacity = 1)
    val serversUnreachableEvent = MutableSharedGlowPlayer<Unit>(extraBufferCapacity = 1)
    val queueVideos = MutableStateGlowPlayer<List<Video>>(emptyList())
    val soundOnlyHeld = MutableStateGlowPlayer(false)
    val videoQueueStore = mockk<io.github.clientelitle.glowplayer.data.video.VideoQueueStore>(relaxed = true)
    val recentQueues =
        mockk<io.github.clientelitle.glowplayer.data.video.RecentVideoQueues>(relaxed = true) { coEvery { find(any()) } returns null }
    val queueSources = mockk<io.github.clientelitle.glowplayer.data.repository.PlaylistQueueSources>(relaxed = true)
    val musicCurrentTrack = MutableStateGlowPlayer<MusicTrack?>(null)
    val autoplayEnabled = MutableStateGlowPlayer(true)
    val continueWatchingEnabled = MutableStateGlowPlayer(true)
    val continueWatchingDismissed = MutableStateGlowPlayer<String?>(null)
    val rytdEnabled = MutableStateGlowPlayer(false)
    val isSubscribed = MutableStateGlowPlayer(false)
    val subscription = MutableStateGlowPlayer<ChannelSubscription?>(null)
    val likeState = MutableStateGlowPlayer<String?>(null)

    init {
        mockkObject(EnhancedPlayerManager.Companion)
        every { EnhancedPlayerManager.getInstance() } returns playerManager
        every { playerManager.playerState } returns playerState
        every { playerManager.playbackAbandonedEvent } returns playbackAbandonedEvent
        every { playerManager.serversUnreachableEvent } returns serversUnreachableEvent
        every { playerManager.queueVideos } returns queueVideos
        every { playerManager.soundOnlyHeld } returns soundOnlyHeld
        every { playerManager.holdSoundOnly(any()) } answers { soundOnlyHeld.value = firstArg() }
        every { playerManager.currentQueueIndexState } returns MutableStateGlowPlayer(-1)
        every { playerManager.getPlayer() } returns null
        every { playerManager.isPreparedForPlayback(any()) } returns false
        every { playerManager.isReachedByQueueAdvance(any()) } returns false

        // Reset the real singleton before spying it so the reset is not a recorded call.
        GlobalPlayerState.setCurrentVideo(null)
        GlobalPlayerState.setExplicitBackgroundPlaybackActive(false)
        GlobalPlayerState.hideMiniPlayer()
        mockkObject(GlobalPlayerState)

        mockkObject(EnhancedMusicPlayerManager)
        every { EnhancedMusicPlayerManager.currentTrack } returns musicCurrentTrack
        every { EnhancedMusicPlayerManager.stop() } just Runs
        every { EnhancedMusicPlayerManager.clearCurrentTrack() } just Runs

        mockkObject(NetworkState)
        every { NetworkState.isOnWifi(any()) } returns false
        every { NetworkState.isOnline(any()) } returns true

        mockkObject(InnerTubeVideoStreamExtractor)
        coEvery { InnerTubeVideoStreamExtractor.extract(any(), any()) } returns null

        mockkObject(YouTube)
        coEvery {
            YouTube.player(any(), any(), any(), any(), any(), any(), any())
        } returns Result.failure(IllegalStateException("premiere probe stubbed"))

        mockkObject(PlayerDiagnostics)
        every { PlayerDiagnostics.logWarning(any(), any()) } just Runs

        mockkObject(GlowPlayerNeuroEngine.Companion)
        coEvery { GlowPlayerNeuroEngine.onVideoInteraction(any<Context>(), any(), any(), any()) } returns null
        every { GlowPlayerNeuroEngine.onVideoInteractionAsync(any(), any(), any(), any()) } just Runs

        every { context.applicationContext } returns context
        every { context.getString(any()) } answers { "res:${firstArg<Int>()}" }
        every { context.getString(any(), *anyVararg()) } answers { "res:${firstArg<Int>()}" }

        every { playerPreferences.shortsContentEnabled } returns flowOf(true)
        every { playerPreferences.originalTitles } returns flowOf(false)
        every { playerPreferences.effectiveVideoNotesEnabled } returns flowOf(false)
        every { playerPreferences.miniPlayerContinueWatchingEnabled } returns continueWatchingEnabled
        every { playerPreferences.continueWatchingDismissed } returns continueWatchingDismissed
        every { playerPreferences.autoplayEnabled } returns autoplayEnabled
        every { playerPreferences.upcomingVideoReminderIds } returns flowOf(emptySet())
        every { playerPreferences.rytdEnabled } returns rytdEnabled
        every { playerPreferences.defaultQualityWifi } returns flowOf(VideoQuality.AUTO)
        every { playerPreferences.defaultQualityCellular } returns flowOf(VideoQuality.AUTO)
        every { playerPreferences.preferredAudioLanguage } returns flowOf("original")
        every { playerPreferences.preferredSubtitleLanguage } returns flowOf(CaptionTrackResolver.NO_PREFERRED_LANGUAGE)
        every { playerPreferences.videoCodecPriority } returns flowOf("auto")
        every { playerPreferences.limitFrameRate30 } returns flowOf(false)
        every { playerPreferences.rememberPlaybackSpeed } returns flowOf(false)
        every { playerPreferences.playbackSpeed } returns flowOf(1f)
        every { playerPreferences.musicAtNormalSpeed } returns flowOf(false)
        every { playerPreferences.speedPerChannel } returns flowOf(false)

        coEvery { viewHistory.getLatestUnfinishedVideo() } returns null
        every { viewHistory.getPlaybackPosition(any()) } returns flowOf(0L)
        coEvery { viewHistory.getSavedPosition(any()) } returns 0L

        coEvery { videoDownloadManager.findLocalCopy(any()) } returns null
        coEvery { videoDownloadManager.getSponsorBlockData(any()) } returns null
        coEvery { offlineSubtitleStore.load(any()) } returns emptyList()
        coEvery { localSubtitles.picked(any()) } returns emptyList()
        coEvery { localSubtitles.beside(any()) } returns emptyList()

        coEvery { repository.getVideoComments(any(), any()) } returns CommentsPageResult.EMPTY

        every { subscriptionRepository.isSubscribed(any()) } returns isSubscribed
        every { subscriptionRepository.getSubscription(any()) } returns subscription
        every { likedVideosRepository.getLikeState(any()) } returns likeState
    }

    private fun lifecyclePlaybackSettings() =
        LifecyclePlaybackSettings(startVideosPaused = startVideosPaused, openVideosFullscreen = openVideosFullscreen)

    fun createViewModel(): VideoPlayerViewModel =
        VideoPlayerViewModel(
            context = context,
            repository = repository,
            transcriptRepository = transcriptRepository,
            viewHistory = viewHistory,
            engagement = engagement,
            playlistRepository = playlistRepository,
            playerPreferences = playerPreferences,
            videoDownloadManager = videoDownloadManager,
            videoQueueStore = videoQueueStore,
            recentQueues = recentQueues,
            queueSources = queueSources,
            watchLaterCleanup = mockk(relaxed = true),
            offlineSubtitleStore = offlineSubtitleStore,
            localSubtitles = localSubtitles,
            sponsorBlockRepository = sponsorBlockRepository,
            liveChatRepository = liveChatRepository,
            homeFeedCacheRepository = homeFeedCacheRepository,
            playerManager = playerManager,
            upcomingPremiereProbe = UpcomingPremiereProbe(),
            playbackResolver =
                PlaybackLoadResolver(
                    repository = repository,
                    viewHistory = viewHistory,
                    playerPreferences = playerPreferences,
                    videoDownloadManager = videoDownloadManager,
                    sponsorBlockRepository = sponsorBlockRepository,
                    networkDispatcher = testDispatcher,
                    ioDispatcher = testDispatcher,
                    context = mockk(relaxed = true),
                ),
            notesRepository = mockk(relaxed = true),
            videoStats = videoStats,
            localMediaDetails = mockk { coEvery { enrich(any()) } returns null },
            lifecyclePlayback = mockk { every { settings } answers { lifecyclePlaybackSettings() } },
            autoDownload = autoDownload,
            resetYouTubeSession = mockk(relaxed = true),
            feedback = mockk(relaxed = true),
            externalPlayer = mockk(relaxed = true),
            networkDispatcher = testDispatcher,
            ioDispatcher = testDispatcher,
        )

    fun close() {
        unmockkAll()
    }

    companion object {
        fun video(
            id: String,
            title: String = "Title $id",
            channelId: String = "channel_$id",
            isUpcoming: Boolean = false,
        ): Video =
            Video(
                id = id,
                title = title,
                channelName = "Channel $id",
                channelId = channelId,
                thumbnailUrl = "https://example.invalid/$id.jpg",
                duration = 120,
                viewCount = 1L,
                uploadDate = "2026-01-01",
                channelThumbnailUrl = "https://example.invalid/$channelId-avatar.jpg",
                isUpcoming = isUpcoming,
            )

        fun historyEntity(
            id: String,
            positionMs: Long = 30_000L,
            durationMs: Long = 120_000L,
        ): WatchHistoryEntity =
            WatchHistoryEntity(
                videoId = id,
                position = positionMs,
                duration = durationMs,
                timestamp = 1_000L,
                title = "Title $id",
                thumbnailUrl = "https://example.invalid/$id.jpg",
                channelName = "Channel $id",
                channelId = "channel_$id",
                isMusic = false,
            )
    }
}
