package io.github.clientelitle.glowplayer.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.clientelitle.glowplayer.data.profile.StoreScope
import io.github.clientelitle.glowplayer.platform.AppUiMode
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.map
import javax.inject.Inject

private val Context.appUiModeDataStore: DataStore<Preferences> by safePreferencesDataStore(name = "app_ui_mode", scope = StoreScope.DEVICE)

/** Stores the interface override independently from playback preferences. */
class AppUiModePreferences
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val appContext = context.applicationContext

        val mode: GlowPlayer<AppUiMode> =
            appContext.appUiModeDataStore.data.map { preferences ->
                AppUiMode.fromStorage(preferences[MODE])
            }

        suspend fun setMode(mode: AppUiMode) {
            appContext.appUiModeDataStore.edit { preferences ->
                preferences[MODE] = mode.name
            }
        }

        private companion object {
            val MODE = stringPreferencesKey("mode")
        }
    }
