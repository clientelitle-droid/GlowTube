package io.github.clientelitle.glowplayer.ui.components.profiles

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.model.Video
import io.github.clientelitle.glowplayer.data.profile.ActiveProfile
import io.github.clientelitle.glowplayer.data.profile.PendingWatchLater
import io.github.clientelitle.glowplayer.data.profile.ProfileRegistryState
import io.github.clientelitle.glowplayer.data.profile.ProfileRepository
import io.github.clientelitle.glowplayer.data.profile.ProfileSwitcher
import io.github.clientelitle.glowplayer.data.profile.SwitchRefusal
import io.github.clientelitle.glowplayer.data.profile.SwitchResult
import io.github.clientelitle.glowplayer.ui.components.layout.topbar.TopBarAccountSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.first
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.glowplayer.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Optional
import javax.inject.Inject

/** Who is in and the way to someone else, for the profile avatar in a top bar. A switch that works restarts the app. */
@HiltViewModel
class ProfileSwitchViewModel
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val profiles: ProfileRepository,
        private val switcher: ProfileSwitcher,
        private val pendingWatchLater: PendingWatchLater,
        preferences: PlayerPreferences,
        sheetEntry: Optional<ProfileSheetEntry>,
    ) : ViewModel() {
        /** The extra row a build with sign-in puts in the sheet; null in every other build. */
        val sheetEntry: ProfileSheetEntry? = sheetEntry.orElse(null)

        val state: StateGlowPlayer<ProfileRegistryState?> = profiles.state.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        /** Whether the top bars show the avatar, whether its menu holds Settings, and whether they show the bell; null until read. */
        val topBarAccount: StateGlowPlayer<TopBarAccountSettings?> =
            combine(
                preferences.showProfileInTopBar,
                preferences.settingsInProfileMenu,
                preferences.showNotificationsInTopBar,
                ::TopBarAccountSettings,
            ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        val runningId: String = ActiveProfile.get(context).id

        /** This is the first process after a switch: what a cold start would ask has been answered. */
        val afterSwitch: Boolean = ActiveProfile.get(context).afterSwitch

        /** Why the last switch didn't happen; null while there is nothing to say. */
        private val _refused = MutableStateGlowPlayer<SwitchRefused?>(null)
        val refused: StateGlowPlayer<SwitchRefused?> = _refused.asStateGlowPlayer()

        private var switching = false

        /** Switches to [id], which opens [link] once the app is back. */
        fun switchTo(
            id: String,
            link: String? = null,
        ) {
            if (switching || id == runningId) return
            switching = true
            viewModelScope.launch {
                val result =
                    try {
                        switcher.switchTo(id, link)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                if (result !is SwitchResult.Restarting) _refused.value = SwitchRefused((result as? SwitchResult.Refused)?.reason)
                switching = false
            }
        }

        private val _savedIn = MutableStateGlowPlayer<Set<String>>(emptySet())

        /** The profiles whose Watch Later gets the video last passed to [loadSavedIn] once they open. */
        val savedIn: StateGlowPlayer<Set<String>> = _savedIn.asStateGlowPlayer()

        fun loadSavedIn(videoId: String) {
            _savedIn.value = emptySet()
            viewModelScope.launch {
                val ids =
                    profiles.state
                        .first()
                        .profiles
                        .map { it.id }
                _savedIn.value = pendingWatchLater.holding(videoId, ids - runningId)
            }
        }

        /** Saves [video] to the Watch Later of [profileId], or takes it back while that profile hasn't opened yet. */
        fun toggleWatchLater(
            profileId: String,
            video: Video,
        ) {
            viewModelScope.launch {
                try {
                    val saved = pendingWatchLater.toggle(profileId, video)
                    _savedIn.update { if (saved) it + profileId else it - profileId }
                } catch (e: IOException) {
                    Log.w("ProfileSwitchViewModel", "Could not save the video for another profile", e)
                }
            }
        }

        /** Keeps the running profile's splash tone in the registry, for a switch back to it. */
        fun recordSplashTone(tone: String) {
            viewModelScope.launch { profiles.setSplashTone(runningId, tone) }
        }

        fun consumeRefused() {
            _refused.value = null
        }
    }

/** A switch that didn't happen, and why, when the switcher said. */
data class SwitchRefused(
    val reason: SwitchRefusal?,
)
