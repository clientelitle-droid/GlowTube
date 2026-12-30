package io.github.clientelitle.glowplayer.ui.screens.settings.downloads

import android.content.Context
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.clientelitle.glowplayer.data.local.ChannelSubscription
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.local.SubscriptionRepository
import io.github.clientelitle.glowplayer.data.video.DownloadBatchQuality
import io.github.clientelitle.glowplayer.notification.BackgroundWorkPolicy
import io.github.clientelitle.glowplayer.notification.SubscriptionCheckWorker
import io.github.clientelitle.glowplayer.ui.screens.settings.SettingsViewModel
import io.github.clientelitle.glowplayer.ui.screens.settings.notifications.NotificationSettingsViewModel
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.map
import javax.inject.Inject

@HiltViewModel
class ChannelAutoDownloadViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val preferences: PlayerPreferences,
        subscriptionRepository: SubscriptionRepository,
    ) : SettingsViewModel() {
        val enabled = preferences.channelAutoDownloadEnabled.asState(false)
        val quality = preferences.channelAutoDownloadQuality.asState(DownloadBatchQuality.SAME_AS_DOWNLOADS)
        val shorts = preferences.channelAutoDownloadShorts.asState(false)
        val wifiOnly = preferences.channelAutoDownloadWifiOnly.asState(true)
        val intervalMinutes = preferences.subscriptionCheckIntervalMinutes.asState(NotificationSettingsViewModel.DEFAULT_INTERVAL_MINUTES)
        val chosen = preferences.autoDownloadChannels.asState(emptySet())

        /** Every subscription, music ones included, sorted by name. */
        val channels: StateGlowPlayer<List<ChannelSubscription>> =
            subscriptionRepository
                .getAllSubscriptions()
                .map { list -> list.sortedBy { it.channelName.lowercase() } }
                .asState(emptyList())

        private val _backgroundAllowed = MutableStateGlowPlayer(BackgroundWorkPolicy.isBackgroundWorkUnrestricted(context))
        val backgroundAllowed: StateGlowPlayer<Boolean> = _backgroundAllowed.asStateGlowPlayer()

        /** Re-reads the battery exemption; a newly granted one runs the check the restriction held back. */
        fun refreshBackgroundWork() {
            val allowed = BackgroundWorkPolicy.isBackgroundWorkUnrestricted(context)
            if (allowed && !_backgroundAllowed.value && enabled.value) SubscriptionCheckWorker.runImmediateCheck(context)
            _backgroundAllowed.value = allowed
        }

        fun setEnabled(value: Boolean) = write { preferences.setChannelAutoDownloadEnabled(value) }

        fun setQuality(value: DownloadBatchQuality) = write { preferences.setChannelAutoDownloadQuality(value) }

        fun setShorts(value: Boolean) = write { preferences.setChannelAutoDownloadShorts(value) }

        fun setWifiOnly(value: Boolean) = write { preferences.setChannelAutoDownloadWifiOnly(value) }

        fun setInterval(minutes: Int) = write { preferences.setSubscriptionCheckIntervalMinutes(minutes) }

        fun setChannel(
            channelId: String,
            on: Boolean,
        ) = write { preferences.setChannelAutoDownload(channelId, on) }

        fun checkNow() = SubscriptionCheckWorker.runImmediateCheck(context)
    }
