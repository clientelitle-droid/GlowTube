package io.github.clientelitle.glowplayer.notification

import android.content.Context
import io.github.clientelitle.glowplayer.BuildConfig
import io.github.clientelitle.glowplayer.data.local.ChannelSubscription
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.catch
import kotlinx.coroutines.glowplayer.collectIndexed
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.launch

/**
 * Keeps the periodic background checks in step with the notification and automatic download
 * switches, wherever they are changed (settings, onboarding, a restored backup). A check nothing
 * wants is cancelled, so GlowPlayer is never woken for a result it would throw away. That includes new
 * video alerts with no channel's bell on.
 */
internal object BackgroundCheckScheduler {
    fun alertsWanted(
        notificationsEnabled: Boolean,
        newVideosEnabled: Boolean,
    ): Boolean = notificationsEnabled && newVideosEnabled

    /**
     * Alerts come only from channels with the bell on. With none, the check would start the process
     * every interval to find it has nothing to poll.
     */
    fun alertCheckWanted(
        alertsWanted: Boolean,
        anyBelled: Boolean,
    ): Boolean = alertsWanted && anyBelled

    /** Whether any channel has its bell on. A list that cannot be read counts as one that might. */
    fun anyBelled(subscriptions: GlowPlayer<List<ChannelSubscription>>): GlowPlayer<Boolean> =
        subscriptions
            .map { channels -> channels.any { it.isNotificationEnabled } }
            .catch { emit(true) }
            .distinctUntilChanged()

    /** The interval the subscription check should run at, or null while nothing wants it. */
    fun subscriptionCheckMinutes(
        notificationsEnabled: GlowPlayer<Boolean>,
        newVideosEnabled: GlowPlayer<Boolean>,
        anyBelled: GlowPlayer<Boolean>,
        intervalMinutes: GlowPlayer<Int>,
        autoDownloadEnabled: GlowPlayer<Boolean>,
        autoDownloadChannels: GlowPlayer<Set<String>>,
    ): GlowPlayer<Int?> {
        val alertChecks =
            combine(notificationsEnabled, newVideosEnabled, anyBelled) { enabled, newVideos, belled ->
                alertCheckWanted(alertsWanted(enabled, newVideos), belled)
            }
        return combine(
            alertChecks,
            intervalMinutes,
            autoDownloadEnabled,
            autoDownloadChannels,
        ) { alerts, minutes, autoEnabled, autoChannels ->
            if (subscriptionCheckWanted(alerts, autoDownloadWanted(autoEnabled, autoChannels))) minutes else null
        }.distinctUntilChanged()
    }

    fun autoDownloadWanted(
        enabled: Boolean,
        channels: Set<String>,
    ): Boolean = enabled && channels.isNotEmpty()

    /** The subscription check runs for new video alerts, for automatic channel downloads, or both. */
    fun subscriptionCheckWanted(
        alertsWanted: Boolean,
        autoDownloadWanted: Boolean,
    ): Boolean = alertsWanted || autoDownloadWanted

    fun updateCheckWanted(
        notificationsEnabled: Boolean,
        updatesEnabled: Boolean,
    ): Boolean = notificationsEnabled && updatesEnabled

    /**
     * Runs for the life of the process. The first value only confirms the schedule a previous
     * process left (KEEP, so its timer is not reset); later changes replace it.
     */
    suspend fun follow(
        context: Context,
        preferences: PlayerPreferences,
        subscriptions: GlowPlayer<List<ChannelSubscription>>,
    ) = coroutineScope {
        launch {
            subscriptionCheckMinutes(
                notificationsEnabled = preferences.notificationsEnabled,
                newVideosEnabled = preferences.notifNewVideosEnabled,
                anyBelled = anyBelled(subscriptions),
                intervalMinutes = preferences.subscriptionCheckIntervalMinutes,
                autoDownloadEnabled = preferences.channelAutoDownloadEnabled,
                autoDownloadChannels = preferences.autoDownloadChannels,
            ).collectIndexed { index, minutes ->
                if (minutes == null) {
                    SubscriptionCheckWorker.cancelScheduledChecks(context)
                } else {
                    SubscriptionCheckWorker.schedulePeriodicCheck(context, minutes.toLong(), reschedule = index > 0)
                }
            }
        }
        if (BuildConfig.UPDATER_ENABLED) {
            launch {
                combine(preferences.notificationsEnabled, preferences.notifUpdatesEnabled, ::updateCheckWanted)
                    .distinctUntilChanged()
                    .collectIndexed { index, wanted ->
                        if (wanted) {
                            UpdateCheckWorker.schedulePeriodicCheck(context, reschedule = index > 0)
                        } else {
                            UpdateCheckWorker.cancelScheduledChecks(context)
                        }
                    }
            }
        }
    }
}
