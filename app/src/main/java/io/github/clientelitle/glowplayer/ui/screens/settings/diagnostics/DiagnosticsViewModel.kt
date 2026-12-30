package io.github.clientelitle.glowplayer.ui.screens.settings.diagnostics

import android.content.Context
import android.net.Uri
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.profile.ActiveProfile
import io.github.clientelitle.glowplayer.data.profile.ProfileRegistryState
import io.github.clientelitle.glowplayer.data.profile.ProfileRepository
import io.github.clientelitle.glowplayer.data.profile.ProfileSwitcher
import io.github.clientelitle.glowplayer.data.profile.SlicePart
import io.github.clientelitle.glowplayer.data.recommendation.snapshot.HomeSnapshotStore
import io.github.clientelitle.glowplayer.data.shorts.log.ShortsReelLog
import io.github.clientelitle.glowplayer.player.error.PlaybackErrorLog
import io.github.clientelitle.glowplayer.player.stream.ResetYouTubeSession
import io.github.clientelitle.glowplayer.ui.screens.settings.SettingsViewModel
import io.github.clientelitle.glowplayer.utils.DeviceInfo
import io.github.clientelitle.glowplayer.utils.GlowPlayerDiagnostics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import javax.inject.Inject

@HiltViewModel
class DiagnosticsViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val preferences: PlayerPreferences,
        private val snapshots: HomeSnapshotStore,
        private val shortsLog: ShortsReelLog,
        private val resetYouTubeSession: ResetYouTubeSession,
        private val profiles: ProfileRepository,
        private val switcher: ProfileSwitcher,
        private val playbackErrors: PlaybackErrorLog,
    ) : SettingsViewModel() {
        val device: DeviceInfo by lazy { GlowPlayerDiagnostics.deviceInfo(context) }

        private val _session = MutableStateGlowPlayer<LogState>(LogState.Loading)
        private val _crashes = MutableStateGlowPlayer<LogState>(LogState.Loading)
        val session: StateGlowPlayer<LogState> = _session.asStateGlowPlayer()
        val crashes: StateGlowPlayer<LogState> = _crashes.asStateGlowPlayer()

        private var sessionText = ""

        val recordingSnapshots: StateGlowPlayer<Boolean> = preferences.homeSnapshotRecording.asState(false)
        val titlePhrases: StateGlowPlayer<Boolean> = preferences.homeTitlePhrases.asState(true)

        private val _snapshotCount = MutableStateGlowPlayer(0)
        val snapshotCount: StateGlowPlayer<Int> = _snapshotCount.asStateGlowPlayer()

        private val _hasShortsLog = MutableStateGlowPlayer(false)
        val hasShortsLog: StateGlowPlayer<Boolean> = _hasShortsLog.asStateGlowPlayer()

        init {
            viewModelScope.launch { _snapshotCount.value = snapshots.count() }
            viewModelScope.launch { _hasShortsLog.value = !shortsLog.isEmpty() }
            viewModelScope.launch(Dispatchers.IO) {
                sessionText = GlowPlayerDiagnostics.readSessionLogs()
                _session.value = parseLog(sessionText, ::logcatLevel)
                _crashes.value = parseLog(GlowPlayerDiagnostics.crashLogsOrNull(context), ::crashLevel)
            }
        }

        /** Switching recording off deletes the snapshots and the Shorts log already kept. */
        fun setRecordingSnapshots(enabled: Boolean) =
            write {
                preferences.setHomeSnapshotRecording(enabled)
                if (!enabled) {
                    snapshots.clear()
                    shortsLog.clear()
                    _snapshotCount.value = 0
                    _hasShortsLog.value = false
                }
            }

        fun setTitlePhrases(enabled: Boolean) = write { preferences.setHomeTitlePhrases(enabled) }

        suspend fun exportSnapshot(uri: Uri): Boolean = export(uri) { snapshots.exportLatest(it) }

        suspend fun exportShortsLog(uri: Uri): Boolean = export(uri) { shortsLog.export(it) }

        private suspend fun export(
            uri: Uri,
            write: suspend (OutputStream) -> Boolean,
        ): Boolean =
            withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { write(it) } ?: false }
                    .getOrDefault(false)
            }

        suspend fun report(): String =
            withContext(Dispatchers.IO) { GlowPlayerDiagnostics.buildFullReport(context, sessionText, playbackErrors.recent()) }

        fun clearCrashes() =
            write {
                withContext(Dispatchers.IO) { GlowPlayerDiagnostics.clearCrashLogs(context) }
                _crashes.value = LogState.Empty
            }

        suspend fun resetSession() = resetYouTubeSession()

        val profileState: StateGlowPlayer<ProfileRegistryState?> = profiles.state.asState(null)
        val runningProfileId: String = ActiveProfile.get(context).id

        fun addProfile(
            name: String,
            copy: Set<SlicePart> = emptySet(),
        ) = write { profiles.create(name, copy = copy) }

        fun deleteProfile(id: String) = write { profiles.delete(id) }

        fun setRunningProfilePhoto(source: Uri) = write { profiles.setPhoto(runningProfileId, source) }

        fun switchProfile(id: String) = write { switcher.switchTo(id) }
    }
