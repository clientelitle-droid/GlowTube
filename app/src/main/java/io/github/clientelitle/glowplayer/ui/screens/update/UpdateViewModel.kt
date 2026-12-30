package io.github.clientelitle.glowplayer.ui.screens.update

import android.content.Intent
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.update.AppRelease
import io.github.clientelitle.glowplayer.data.update.ReleaseNotes
import io.github.clientelitle.glowplayer.data.update.UpdateRepository
import io.github.clientelitle.glowplayer.data.update.parseReleaseNotes
import io.github.clientelitle.glowplayer.updater.AppUpdateInstaller
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.flatMapLatest
import kotlinx.coroutines.glowplayer.flowOf
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val STOP_TIMEOUT_MS = 5_000L

@Immutable
data class UpdateUiState(
    val release: AppRelease? = null,
    val notes: ReleaseNotes? = null,
    val stage: UpdateStage = UpdateStage.Available,
    val loading: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class UpdateViewModel
    @Inject
    constructor(
        private val updates: UpdateRepository,
        private val installer: AppUpdateInstaller,
        private val preferences: PlayerPreferences,
    ) : ViewModel() {
        private val canInstall = MutableStateGlowPlayer(installer.canInstall())
        private val loading = MutableStateGlowPlayer(updates.latest.value == null)

        val state: StateGlowPlayer<UpdateUiState> =
            combine(
                updates.latest.flatMapLatest { release ->
                    if (release == null) {
                        flowOf(UpdateUiState())
                    } else {
                        val notes = parseReleaseNotes(release.notes)
                        combine(
                            installer.state(release.version),
                            canInstall,
                            installer.installPhase,
                        ) { download, allowed, install ->
                            UpdateUiState(release, notes, updateStage(download, allowed, install))
                        }
                    }
                },
                loading,
            ) { state, isLoading -> state.copy(loading = isLoading && state.release == null) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UpdateUiState(loading = loading.value))

        init {
            if (loading.value) {
                viewModelScope.launch {
                    runCatching { updates.fetch() }
                    loading.value = false
                }
            }
        }

        /** Runs the action the current stage offers; the permission stage is handled by the screen. */
        fun primaryAction() {
            val current = state.value
            val release = current.release ?: return
            when (val stage = current.stage) {
                UpdateStage.Available -> installer.download(release)
                is UpdateStage.Failed -> if (stage.retriesInstall) install(release) else installer.download(release)
                UpdateStage.Ready, UpdateStage.Confirming -> install(release)
                else -> Unit
            }
        }

        fun cancelDownload() = installer.cancel()

        fun installPermissionIntent(): Intent = installer.installPermissionIntent()

        /** Android's confirmation for the waiting install, or null if there is none to show again. */
        fun confirmationIntent(): Intent? = installer.confirmationIntent()

        fun skip() {
            val release = state.value.release ?: return
            viewModelScope.launch { updates.skip(release.version) }
            installer.cancel()
        }

        fun stopOpeningAtLaunch() {
            viewModelScope.launch { preferences.setUpdatePageOnLaunch(false) }
        }

        /** Re-reads what may have changed while the user was in system settings or the installer. */
        fun onResume() {
            canInstall.value = installer.canInstall()
            installer.reconcile()
        }

        private fun install(release: AppRelease) {
            viewModelScope.launch { installer.install(release.version) }
        }
    }
