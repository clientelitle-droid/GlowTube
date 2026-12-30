package io.github.clientelitle.glowplayer.ui.components.shared.quickactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.data.account.AccountLibrary
import io.github.clientelitle.glowplayer.data.contentfilter.aislist.AiChannelReporter
import io.github.clientelitle.glowplayer.data.contentfilter.aislist.AiReportCheck
import io.github.clientelitle.glowplayer.data.contentfilter.aislist.AiReportResult
import io.github.clientelitle.glowplayer.data.engagement.LikedMediaUseCase
import io.github.clientelitle.glowplayer.data.engagement.VideoEngagementUseCase
import io.github.clientelitle.glowplayer.data.engagement.VideoFeedbackUseCase
import io.github.clientelitle.glowplayer.data.local.PlaylistRepository
import io.github.clientelitle.glowplayer.data.local.SavedShorts
import io.github.clientelitle.glowplayer.data.local.ViewHistory
import io.github.clientelitle.glowplayer.data.local.entity.DownloadItemStatus
import io.github.clientelitle.glowplayer.data.local.entity.PlaylistVideoCrossRef
import io.github.clientelitle.glowplayer.data.model.Video
import io.github.clientelitle.glowplayer.data.model.VideoCollaborator
import io.github.clientelitle.glowplayer.data.music.model.MusicTrack
import io.github.clientelitle.glowplayer.data.music.video.MusicVideoVersions
import io.github.clientelitle.glowplayer.data.repository.YouTubeRepository
import io.github.clientelitle.glowplayer.data.video.AutoDownloadTrigger
import io.github.clientelitle.glowplayer.data.video.VideoDownloadManager
import io.github.clientelitle.glowplayer.data.video.VideoDownloadOptions
import io.github.clientelitle.glowplayer.data.video.VideoDownloadOptionsLoader
import io.github.clientelitle.glowplayer.player.EnhancedMusicPlayerManager
import io.github.clientelitle.glowplayer.player.EnhancedPlayerManager
import io.github.clientelitle.glowplayer.player.GlobalPlayerState
import io.github.clientelitle.glowplayer.player.PlaybackTarget
import io.github.clientelitle.glowplayer.ui.screens.player.state.hasVisibleQueue
import io.github.clientelitle.glowplayer.utils.ThumbnailUrlResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.glowplayer.MutableSharedGlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharedGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asSharedGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.first
import kotlinx.coroutines.glowplayer.launchIn
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.onEach
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.glowplayer.update
import kotlinx.coroutines.launch
import java.util.Optional
import javax.inject.Inject
import javax.inject.Provider
import io.github.clientelitle.glowplayer.data.music.PlaylistRepository as MusicPlaylistRepository

private const val SHARING_TIMEOUT_MS = 5_000L
private const val MAX_AVATARS = 3

/**
 * State and actions behind every video menu and card: Watch later, subscriptions, downloads, feed
 * feedback and the queue. It never speaks to the viewer itself; each outcome is a
 * [QuickActionMessage] the shell shows on the app's snackbar, with an undo where one exists.
 */
@HiltViewModel
class QuickActionsViewModel
    @Inject
    constructor(
        private val repository: YouTubeRepository,
        private val playlistRepository: PlaylistRepository,
        videoDownloadManager: VideoDownloadManager,
        private val engagement: VideoEngagementUseCase,
        private val feedback: VideoFeedbackUseCase,
        private val downloadOptions: VideoDownloadOptionsLoader,
        private val likedMedia: LikedMediaUseCase,
        private val playerManager: Provider<EnhancedPlayerManager>,
        private val musicVideos: MusicVideoVersions,
        private val autoDownload: AutoDownloadTrigger,
        private val aiReporter: AiChannelReporter,
        private val viewHistory: ViewHistory,
        private val musicPlaylists: MusicPlaylistRepository,
        private val savedShorts: SavedShorts,
        private val accountLibrary: Optional<AccountLibrary> = Optional.empty(),
    ) : ViewModel() {
        val watchLaterIds: StateGlowPlayer<Set<String>> =
            playlistRepository
                .getWatchLaterIdsGlowPlayer()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SHARING_TIMEOUT_MS), emptySet())

        private val _subscribedChannelIds = MutableStateGlowPlayer<Set<String>>(emptySet())
        val subscribedChannelIds: StateGlowPlayer<Set<String>> = _subscribedChannelIds.asStateGlowPlayer()

        val downloadedVideoIds: StateGlowPlayer<Set<String>> =
            videoDownloadManager.allDownloads
                .map { list ->
                    list
                        .filter { it.overallStatus == DownloadItemStatus.COMPLETED && it.items.isNotEmpty() }
                        .map { it.download.videoId }
                        .toSet()
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SHARING_TIMEOUT_MS), emptySet())

        /** Whether the video menu offers "Report AI channel"; the viewer opts in from Settings. */
        val aiReportEnabled: StateGlowPlayer<Boolean> =
            aiReporter.enabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SHARING_TIMEOUT_MS), false)

        private val _messages = MutableSharedGlowPlayer<QuickActionMessage>(extraBufferCapacity = 4)
        val messages: SharedGlowPlayer<QuickActionMessage> = _messages.asSharedGlowPlayer()

        init {
            autoDownload.queued
                .onEach { videoId -> emit(R.string.auto_download_queued, undo = QuickActionUndo.AutoDownload(videoId)) }
                .launchIn(viewModelScope)
        }

        private val _pendingDownload = MutableStateGlowPlayer<VideoDownloadOptions?>(null)

        /** The video whose download dialog is open, with its formats already loaded. */
        val pendingDownload: StateGlowPlayer<VideoDownloadOptions?> = _pendingDownload.asStateGlowPlayer()

        private var downloadJob: Job? = null

        /** Channels already being observed; each collector lives as long as this ViewModel, so one per channel. */
        private val observedChannelIds = mutableSetOf<String>()

        fun loadSubscriptionState(channelId: String) {
            if (!observedChannelIds.add(channelId)) return
            viewModelScope.launch {
                engagement.subscriptionState(channelId).collect { subscribed ->
                    _subscribedChannelIds.update { if (subscribed) it + channelId else it - channelId }
                }
            }
        }

        /** Reads the stored state at the moment of the tap, so a tap before the observer's first value can't subscribe twice. */
        fun toggleSubscription(
            channelId: String,
            channelName: String,
            channelThumbnail: String,
        ) {
            viewModelScope.launch {
                val subscribe = !engagement.subscriptionState(channelId).first()
                setSubscription(channelId, channelName, channelThumbnail, subscribe, announce = true)
            }
        }

        private suspend fun setSubscription(
            channelId: String,
            channelName: String,
            channelThumbnail: String,
            subscribe: Boolean,
            announce: Boolean,
        ) {
            runAction {
                val avatar =
                    if (subscribe) {
                        channelThumbnail.takeIf { it.isNotBlank() && !ThumbnailUrlResolver.isYoutubeVideoThumbnail(it) }
                            ?: repository.fetchChannelAvatarById(channelId)
                    } else {
                        channelThumbnail
                    }
                engagement.applySubscription(
                    channelId = channelId,
                    channelName = channelName,
                    channelThumbnail = avatar,
                    subscribed = subscribe,
                ) { subscribed ->
                    _subscribedChannelIds.update { if (subscribed) it + channelId else it - channelId }
                }
                if (announce) {
                    emit(
                        text = if (subscribe) R.string.toast_subscribed_to else R.string.toast_unsubscribed_from,
                        arg = channelName,
                        undo = QuickActionUndo.Subscription(channelId, channelName, avatar, subscribed = !subscribe),
                    )
                }
            }
        }

        fun toggleWatchLater(video: Video) {
            viewModelScope.launch {
                runAction {
                    val saved = feedback.toggleWatchLater(video)
                    emit(
                        text = if (saved) R.string.toast_added_to_watch_later else R.string.toast_removed_from_watch_later,
                        undo = QuickActionUndo.WatchLater(video, saved = !saved),
                    )
                }
            }
        }

        fun removeFromSavedShorts(video: Video) {
            viewModelScope.launch {
                runAction {
                    savedShorts.remove(video.id)?.let { emit(R.string.shorts_unsaved, undo = undoOf(it)) }
                }
            }
        }

        fun removeFromWatchLater(video: Video) {
            viewModelScope.launch {
                runAction {
                    feedback.takeFromWatchLater(video.id)?.let { emit(R.string.toast_removed_from_watch_later, undo = undoOf(it)) }
                }
            }
        }

        /** What only the account had leaves no Undo: GlowPlayer holds nothing to put back. */
        private fun undoOf(removed: List<PlaylistVideoCrossRef>): QuickActionUndo? =
            removed.takeIf { it.isNotEmpty() }?.let(QuickActionUndo::PlaylistRemoval)

        fun unlike(video: Video) {
            viewModelScope.launch {
                runAction {
                    val removed = likedMedia.unlike(setOf(video.id))
                    if (removed.isNotEmpty()) emit(R.string.removed_from_liked_videos, undo = QuickActionUndo.Unlike(removed))
                }
            }
        }

        fun removeFromHistory(video: Video) {
            viewModelScope.launch {
                runAction {
                    val entry = viewHistory.getVideoHistory(video.id).first() ?: return@runAction
                    viewHistory.clearVideoHistory(video.id)
                    musicPlaylists.removeFromHistory(video.id)
                    accountLibrary.ifPresent { viewModelScope.launch { it.removeFromHistory(video.id, entry.isMusic) } }
                    emit(R.string.removed_from_history, undo = QuickActionUndo.HistoryRemoval(entry))
                }
            }
        }

        fun blockChannel(
            video: Video,
            collaborator: VideoCollaborator? = null,
        ) {
            viewModelScope.launch {
                runAction {
                    val blocked = feedback.blockChannel(video, collaborator)
                    emit(R.string.channel_blocked_toast, blocked.channelName, QuickActionUndo.ChannelBlock(blocked.channelId))
                }
            }
        }

        fun markNotInterested(video: Video) {
            viewModelScope.launch {
                runAction {
                    emit(R.string.not_interested_toast, undo = QuickActionUndo.Feedback(feedback.markNotInterested(video)))
                }
            }
        }

        fun markRepetitive(video: Video) {
            viewModelScope.launch {
                runAction {
                    val marked = feedback.markRepetitive(video)
                    val text = if (marked.subject == null) R.string.mark_as_repetitive_toast else R.string.mark_as_repetitive_subject_toast
                    emit(text, arg = marked.subject, undo = QuickActionUndo.Feedback(marked.undo))
                }
            }
        }

        fun markAsWatched(video: Video) {
            viewModelScope.launch {
                runAction {
                    val playing = !video.isShort && GlobalPlayerState.currentVideo.value?.id == video.id
                    val undo = feedback.markWatched(video, gradedAtEnd = playing)
                    emit(R.string.mark_as_watched_toast, undo = QuickActionUndo.Feedback(undo))
                }
            }
        }

        fun markAsUnwatched(video: Video) {
            viewModelScope.launch {
                runAction {
                    emit(R.string.mark_as_unwatched_toast, undo = QuickActionUndo.Feedback(feedback.markUnwatched(video)))
                }
            }
        }

        fun markAsInteresting(video: Video) {
            viewModelScope.launch {
                runAction {
                    emit(R.string.i_like_this_toast, undo = QuickActionUndo.Feedback(feedback.markInterested(video)))
                }
            }
        }

        fun playVideoNext(video: Video) {
            playerManager.get().addVideoToQueueNext(video)
            announceQueued(R.string.play_next_toast)
        }

        /**
         * [video], known only by its id as a shared link brings it, filled in from the watch response.
         * That response is cached, so playing the video afterwards does not fetch it again.
         */
        suspend fun loadLinkedVideo(video: Video): Video? = repository.enrichFromWatchMetadata(video)

        fun addVideoToQueue(video: Video) {
            playerManager.get().addVideoToQueue(video)
            announceQueued(R.string.added_to_queue_toast)
        }

        /** Offers the queue only when this device has one to show: another device keeps its own, and a first video just plays. */
        private fun announceQueued(text: Int) {
            val state = playerManager.get().playerState.value
            val hasQueue = PlaybackTarget.current == null && hasVisibleQueue(state.queueTitle, state.queueSize)
            _messages.tryEmit(QuickActionMessage(text, opensQueue = hasQueue))
        }

        /** A video shared to Download with GlowPlayer: its title and channel first, which name the file. */
        fun requestLinkedDownload(video: Video) {
            viewModelScope.launch { requestDownload(loadLinkedVideo(video) ?: video) }
        }

        /** Loads [video]'s formats, then opens the download dialog; a second tap while loading is ignored. */
        fun requestDownload(video: Video) {
            if (downloadJob?.isActive == true) return
            emit(R.string.toast_fetching_download_links)
            downloadJob =
                viewModelScope.launch {
                    val options = downloadOptions.load(video)
                    if (options == null) emit(R.string.toast_no_download_source) else _pendingDownload.value = options
                }
        }

        /** Confirms something the menu did without the ViewModel, such as a copy on an Android that shows no confirmation. */
        fun announce(
            text: Int,
            arg: String? = null,
        ) = emit(text, arg)

        /** Shows a message a screen already resolved, for wording this menu doesn't own. */
        fun announce(
            text: String,
            undo: QuickActionUndo? = null,
        ) {
            _messages.tryEmit(QuickActionMessage(plainText = text, undo = undo))
        }

        suspend fun checkAiReport(video: Video): AiReportCheck =
            try {
                aiReporter.check(video)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AiReportCheck.LookupFailed
            }

        /** Sends the report after the sheet closes; the snackbar says how AiSList answered. */
        fun sendAiReport(
            handle: String,
            video: Video,
        ) {
            viewModelScope.launch {
                val text =
                    when (aiReporter.submit(handle, video.id)) {
                        AiReportResult.SENT -> R.string.ai_report_sent
                        AiReportResult.BUSY -> R.string.ai_report_busy
                        AiReportResult.RATE_LIMITED -> R.string.ai_report_rate_limited
                        AiReportResult.REJECTED -> R.string.ai_report_rejected
                        AiReportResult.FAILED -> R.string.ai_report_failed
                    }
                emit(text)
            }
        }

        fun dismissDownload() {
            _pendingDownload.value = null
        }

        fun undo(undo: QuickActionUndo) {
            viewModelScope.launch {
                runAction {
                    when (undo) {
                        is QuickActionUndo.WatchLater -> {
                            feedback.setWatchLater(undo.video, undo.saved)
                        }

                        is QuickActionUndo.ChannelBlock -> {
                            feedback.unblockChannel(undo.channelId)
                        }

                        is QuickActionUndo.Subscription -> {
                            setSubscription(undo.channelId, undo.channelName, undo.channelThumbnail, undo.subscribed, announce = false)
                        }

                        is QuickActionUndo.PlaylistRemoval -> {
                            feedback.restorePlaylistVideos(undo.entries)
                        }

                        is QuickActionUndo.PlaylistDeletion -> {
                            playlistRepository.restorePlaylists(undo.playlists)
                        }

                        is QuickActionUndo.Unlike -> {
                            likedMedia.restore(undo.likes)
                        }

                        is QuickActionUndo.HistoryRemoval -> {
                            viewHistory.restoreEntry(undo.entry)
                        }

                        is QuickActionUndo.RestoreFromTrash -> {
                            Unit
                        }

                        is QuickActionUndo.QueueRemoval -> {
                            playerManager.get().restoreRemovedVideo(undo.entry)
                        }

                        is QuickActionUndo.MusicQueueRemoval -> {
                            EnhancedMusicPlayerManager.restoreToQueue(undo.removed)
                        }

                        is QuickActionUndo.AutoDownload -> {
                            autoDownload.undo(undo.videoId)
                        }

                        is QuickActionUndo.Feedback -> {
                            feedback.undo(undo.undo)
                        }
                    }
                }
            }
        }

        /** Avatars for up to three channels, keyed by id, in one bounded round; the repository caches each one. */
        suspend fun channelAvatars(channelIds: List<String>): Map<String, String> {
            val ids = channelIds.filter { it.isNotBlank() }.distinct().take(MAX_AVATARS)
            return ids
                .map { id -> viewModelScope.async { id to runCatching { repository.fetchChannelAvatarById(id) }.getOrDefault("") } }
                .awaitAll()
                .toMap()
        }

        private suspend fun runAction(block: suspend () -> Unit) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emit(R.string.quick_action_failed)
            }
        }

        /** Opens [track] as a video: itself when it is one, its official music video otherwise. */
        fun watchVideo(
            track: MusicTrack,
            open: (videoId: String) -> Unit,
        ) {
            viewModelScope.launch {
                try {
                    musicVideos.videoFor(track)?.let { open(it.videoId) } ?: emit(R.string.music_video_unavailable)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emit(R.string.music_video_failed)
                }
            }
        }

        private fun emit(
            text: Int,
            arg: String? = null,
            undo: QuickActionUndo? = null,
        ) {
            _messages.tryEmit(QuickActionMessage(text, arg, undo))
        }
    }
