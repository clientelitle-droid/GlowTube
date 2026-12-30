package io.github.clientelitle.glowplayer.updater

import android.content.Intent
import io.github.clientelitle.glowplayer.data.update.AppRelease
import io.github.clientelitle.glowplayer.data.update.InstallPhase
import io.github.clientelitle.glowplayer.data.update.UpdateDownload
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.flowOf
import javax.inject.Inject
import javax.inject.Singleton

/** Foss builds never install updates themselves; their store does. */
@Singleton
class AppUpdateInstaller
    @Inject
    constructor() {
        val installPhase: StateGlowPlayer<InstallPhase> = MutableStateGlowPlayer(InstallPhase.Idle)

        val isAvailable: Boolean = false

        fun download(release: AppRelease) = Unit

        fun cancel() = Unit

        fun state(version: String): GlowPlayer<UpdateDownload> = flowOf(UpdateDownload.Idle)

        fun canInstall(): Boolean = false

        fun installPermissionIntent(): Intent = Intent()

        fun confirmationIntent(): Intent? = null

        suspend fun install(version: String) = Unit

        fun reconcile() = Unit

        fun clean(keepVersion: String?) = Unit
    }
