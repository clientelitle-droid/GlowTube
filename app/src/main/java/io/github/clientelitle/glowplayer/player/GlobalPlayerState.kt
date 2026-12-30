package io.github.clientelitle.glowplayer.player

import android.content.Context
import android.util.Log
import androidx.media3.common.util.UnstableApi
import io.github.clientelitle.glowplayer.data.model.Video
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer

/**
 * Mini player expansion states for in-app PiP functionality
 */
enum class MiniPlayerExpansionState {
    COLLAPSED, // Small floating player in corner
    EXPANDED, // Full screen player overlay
    HIDDEN, // Mini player not visible
}

/**
 * Global singleton to manage persistent video player state across the app.
 * Now delegates to EnhancedPlayerManager for actual player operations.
 * Maintains compatibility with existing code while providing enhanced features.
 */
@UnstableApi
object GlobalPlayerState {
    private const val TAG = "GlobalPlayerState"

    private val _currentVideo = MutableStateGlowPlayer<Video?>(null)
    val currentVideo: StateGlowPlayer<Video?> = _currentVideo.asStateGlowPlayer()

    private val _isMiniPlayerVisible = MutableStateGlowPlayer(false)
    val isMiniPlayerVisible: StateGlowPlayer<Boolean> = _isMiniPlayerVisible.asStateGlowPlayer()

    private val _miniPlayerExpansionState = MutableStateGlowPlayer(MiniPlayerExpansionState.HIDDEN)
    val miniPlayerExpansionState: StateGlowPlayer<MiniPlayerExpansionState> = _miniPlayerExpansionState.asStateGlowPlayer()

    private val _isInPipMode = MutableStateGlowPlayer(false)
    val isInPipMode: StateGlowPlayer<Boolean> = _isInPipMode.asStateGlowPlayer()

    private val _isEnteringPip = MutableStateGlowPlayer(false)

    /** Android 15+: the PiP entry animation has started but the window is not in PiP yet. */
    val isEnteringPip: StateGlowPlayer<Boolean> = _isEnteringPip.asStateGlowPlayer()

    private val _isExplicitBackgroundPlaybackActive = MutableStateGlowPlayer(false)
    val isExplicitBackgroundPlaybackActive: StateGlowPlayer<Boolean> =
        _isExplicitBackgroundPlaybackActive.asStateGlowPlayer()

    // Mirrors the video bar for the activity, which decides auto PiP but holds no view model.
    private val _isVideoSoundOnly = MutableStateGlowPlayer(false)
    val isVideoSoundOnly: StateGlowPlayer<Boolean> = _isVideoSoundOnly.asStateGlowPlayer()

    private val _dismissRequested = MutableStateGlowPlayer(false)
    val dismissRequested: StateGlowPlayer<Boolean> = _dismissRequested.asStateGlowPlayer()

    // Delegate to EnhancedPlayerManager for player state. This is the single reactive
    // source of truth for playback; collect playerState for isPlaying/position/duration.
    val playerState: StateGlowPlayer<EnhancedPlayerState> = EnhancedPlayerManager.getInstance().playerState

    /**
     * Initialize the player - delegates to EnhancedPlayerManager.
     */
    fun initialize(context: Context) {
        EnhancedPlayerManager.getInstance().initialize(context)
    }

    /**
     * Cold-start initialization that keeps the disk-bound half of player setup off the main thread.
     *
     * Best effort by design: this runs from the activity's lifecycle scope, so a throw here used to take the
     * launch down, and because the causes are persisted state (buffer preferences, cache index) it kept doing
     * so on every relaunch (#780, #788, #876). The playback entry points call [initialize] themselves while no
     * player exists, so giving up here costs a one-off setup on first playback rather than the whole app.
     */
    suspend fun initializeAsync(context: Context) {
        try {
            EnhancedPlayerManager.getInstance().initializeAsync(context)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            Log.e(TAG, "Cold-start player initialization failed; deferring to on-demand setup", error)
        }
    }

    /**
     * Set PiP mode state.
     */
    fun setPipMode(inPipMode: Boolean) {
        _isInPipMode.value = inPipMode
        _isEnteringPip.value = false
    }

    fun setEnteringPip(entering: Boolean) {
        _isEnteringPip.value = entering
    }

    fun setExplicitBackgroundPlaybackActive(active: Boolean) {
        _isExplicitBackgroundPlaybackActive.value = active
    }

    fun setVideoSoundOnly(soundOnly: Boolean) {
        _isVideoSoundOnly.value = soundOnly
    }

    fun requestDismiss() {
        _dismissRequested.value = true
    }

    /** [requestDismiss] when a screen is there to act on it; left pending, it would close the next video instead. */
    fun requestDismissIfShown() {
        if (_dismissRequested.subscriptionCount.value > 0) requestDismiss()
    }

    fun resetDismiss() {
        _dismissRequested.value = false
    }

    /**
     * Set the current video being played.
     */
    fun setCurrentVideo(video: Video?) {
        _currentVideo.value = video
    }

    /**
     * Show the mini player (collapsed state).
     */
    fun showMiniPlayer() {
        if (_currentVideo.value != null) {
            _isMiniPlayerVisible.value = true
            _miniPlayerExpansionState.value = MiniPlayerExpansionState.COLLAPSED
        }
    }

    /**
     * Hide the mini player.
     */
    fun hideMiniPlayer() {
        _isMiniPlayerVisible.value = false
        _miniPlayerExpansionState.value = MiniPlayerExpansionState.HIDDEN
    }

    /**
     * Set the mini player expansion state.
     */
    fun setMiniPlayerExpansionState(state: MiniPlayerExpansionState) {
        _miniPlayerExpansionState.value = state
        _isMiniPlayerVisible.value = state != MiniPlayerExpansionState.HIDDEN
    }

    /**
     * Collapse the mini player to corner position.
     */
    fun collapseMiniPlayer() {
        if (_currentVideo.value != null) {
            _miniPlayerExpansionState.value = MiniPlayerExpansionState.COLLAPSED
            _isMiniPlayerVisible.value = true
        }
    }

    /**
     * Expand the mini player to full screen overlay.
     */
    fun expandMiniPlayer() {
        if (_currentVideo.value != null) {
            _miniPlayerExpansionState.value = MiniPlayerExpansionState.EXPANDED
            _isMiniPlayerVisible.value = true
        }
    }

    /**
     * Toggle play/pause state - delegates to EnhancedPlayerManager.
     */
    fun togglePlayPause() {
        if (EnhancedPlayerManager.getInstance().isPlaying()) {
            EnhancedPlayerManager.getInstance().pause()
        } else {
            EnhancedPlayerManager.getInstance().play()
        }
    }

    /**
     * Pause playback - delegates to EnhancedPlayerManager.
     */
    fun pause() {
        EnhancedPlayerManager.getInstance().pause()
    }

    /**
     * Resume playback - delegates to EnhancedPlayerManager.
     */
    fun play() {
        EnhancedPlayerManager.getInstance().play()
    }

    /**
     * Stop playback and clear current video.
     */
    fun stop() {
        EnhancedPlayerManager.getInstance().stop()
        _isExplicitBackgroundPlaybackActive.value = false
        _isVideoSoundOnly.value = false
        _currentVideo.value = null
        _isMiniPlayerVisible.value = false
        _miniPlayerExpansionState.value = MiniPlayerExpansionState.HIDDEN
    }

    /**
     * Release the player - delegates to EnhancedPlayerManager.
     */
    fun release() {
        EnhancedPlayerManager.getInstance().release()
        _isExplicitBackgroundPlaybackActive.value = false
        _isVideoSoundOnly.value = false
        _currentVideo.value = null
        _isMiniPlayerVisible.value = false
        _miniPlayerExpansionState.value = MiniPlayerExpansionState.HIDDEN
    }
}
