package io.github.clientelitle.glowplayer.ui.screens.settings.security

import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.applock.AppLock
import io.github.clientelitle.glowplayer.applock.AppLockSettings
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.ui.screens.settings.SettingsViewModel
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import javax.inject.Inject

@HiltViewModel
class SecurityViewModel
    @Inject
    constructor(
        val appLock: AppLock,
        private val preferences: PlayerPreferences,
    ) : SettingsViewModel() {
        val settings: StateGlowPlayer<AppLockSettings?> = appLock.settings

        fun isDeviceSecure(): Boolean = appLock.isDeviceSecure()

        fun setEnabled(enabled: Boolean) = write { preferences.setAppLockEnabled(enabled) }

        fun setDelayMinutes(minutes: Int) = write { preferences.setAppLockDelayMinutes(minutes) }

        fun setHideInRecents(hide: Boolean) = write { preferences.setAppLockHideInRecents(hide) }
    }
