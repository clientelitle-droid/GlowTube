package io.github.clientelitle.glowplayer.ui.screens.settings.appearance

import android.net.Uri
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.local.AppFontPreferences
import io.github.clientelitle.glowplayer.data.local.AppFontSelection
import io.github.clientelitle.glowplayer.data.local.FontImportResult
import io.github.clientelitle.glowplayer.ui.screens.settings.SettingsViewModel
import io.github.clientelitle.glowplayer.ui.theme.AppFont
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import javax.inject.Inject

@HiltViewModel
class FontViewModel
    @Inject
    constructor(
        private val preferences: AppFontPreferences,
    ) : SettingsViewModel() {
        val selection = preferences.selection.asState(AppFontSelection())

        private val _importResult = MutableStateGlowPlayer<FontImportResult?>(null)

        /** What the last file pick did, until the page has said so. */
        val importResult: StateGlowPlayer<FontImportResult?> = _importResult.asStateGlowPlayer()

        fun select(font: AppFont) = write { preferences.setFont(font) }

        fun import(uri: Uri) =
            write {
                val result = preferences.customFonts.import(uri)
                if (result is FontImportResult.Imported) preferences.setCustomFont(result.displayName)
                _importResult.value = result
            }

        fun consumeImportResult() {
            _importResult.value = null
        }
    }
