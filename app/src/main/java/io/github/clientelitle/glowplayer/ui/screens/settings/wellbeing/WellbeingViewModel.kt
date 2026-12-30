package io.github.clientelitle.glowplayer.ui.screens.settings.wellbeing

import android.content.Context
import android.os.SystemClock
import android.util.Log
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.data.local.LocalDataManager
import io.github.clientelitle.glowplayer.data.local.ViewHistory
import io.github.clientelitle.glowplayer.data.recommendation.music.MusicBrainEngine
import io.github.clientelitle.glowplayer.data.recommendation.music.MusicStatsStorage
import io.github.clientelitle.glowplayer.data.stats.LinkedWatchTime
import io.github.clientelitle.glowplayer.data.stats.RecapAggregates
import io.github.clientelitle.glowplayer.data.stats.VideoStatsRecorder
import io.github.clientelitle.glowplayer.data.stats.byDevice
import io.github.clientelitle.glowplayer.data.wellbeing.DailyLimitPolicy
import io.github.clientelitle.glowplayer.data.wellbeing.DailyLimitSettings
import io.github.clientelitle.glowplayer.data.wellbeing.DailyLimitStore
import io.github.clientelitle.glowplayer.notification.ReminderManager
import io.github.clientelitle.glowplayer.ui.screens.settings.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.first
import kotlinx.coroutines.glowplayer.flow
import kotlinx.coroutines.glowplayer.flowOn
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

/** A daily limit change held back until [waitEndsAt], an elapsedRealtime. */
data class PendingLimitChange(
    val next: DailyLimitSettings,
    val waitEndsAt: Long,
)

@HiltViewModel
class WellbeingViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val viewHistory: ViewHistory,
        private val localData: LocalDataManager,
        private val videoStats: VideoStatsRecorder,
        private val musicBrain: MusicBrainEngine,
        private val dailyLimitStore: DailyLimitStore,
        private val linkedWatchTime: LinkedWatchTime,
    ) : SettingsViewModel() {
        /** Measured once per visit, and again at midnight while the page stays open so the week ends on the new today. */
        val summary =
            flow {
                while (true) {
                    val now = ZonedDateTime.now()
                    emit(measureWeek(now.toLocalDate(), now.zone))
                    delay(millisUntilNextDay(now))
                }
            }.flowOn(Dispatchers.Default)
                .asState(null)

        val bedtimeEnabled = localData.bedtimeReminder.asState(false)
        val breakEnabled = localData.breakReminder.asState(false)
        val bedtimeStart = timeOf(localData.bedtimeStartHour, localData.bedtimeStartMinute, DEFAULT_BEDTIME)
        val bedtimeEnd = timeOf(localData.bedtimeEndHour, localData.bedtimeEndMinute, DEFAULT_WAKE)
        val breakMinutes = localData.breakFrequency.asState(DEFAULT_BREAK_MINUTES)

        fun setBedtimeEnabled(enabled: Boolean) =
            write {
                localData.setBedtimeReminder(enabled)
                scheduleBedtime(enabled, bedtimeStart.value)
            }

        fun setBedtimeStart(time: LocalTime) =
            write {
                val end = bedtimeEnd.value
                localData.setBedtimeSchedule(time.hour, time.minute, end.hour, end.minute)
                if (bedtimeEnabled.value) scheduleBedtime(true, time)
            }

        fun setBedtimeEnd(time: LocalTime) =
            write {
                val start = bedtimeStart.value
                localData.setBedtimeSchedule(start.hour, start.minute, time.hour, time.minute)
            }

        fun setBreakEnabled(enabled: Boolean) = write { localData.setBreakReminder(enabled) }

        fun setBreakMinutes(minutes: Int) = write { localData.setBreakFrequency(minutes) }

        val dailyLimit = dailyLimitStore.settings.asState(DailyLimitSettings())

        private val _pendingLimit = MutableStateGlowPlayer<PendingLimitChange?>(null)

        /** A change that loosens a limit already used up today, waiting out its pause before it can be applied. */
        val pendingLimit: StateGlowPlayer<PendingLimitChange?> = _pendingLimit.asStateGlowPlayer()

        fun changeDailyLimit(next: DailyLimitSettings) =
            write {
                val current = dailyLimitStore.settings.first()
                val tally = dailyLimitStore.tally.first()
                if (DailyLimitPolicy.changeNeedsWait(current, next, tally, LocalDate.now().toEpochDay())) {
                    _pendingLimit.value = PendingLimitChange(next, SystemClock.elapsedRealtime() + DailyLimitPolicy.WAIT_MS)
                } else {
                    dailyLimitStore.setSettings(next)
                }
            }

        fun confirmPendingLimit() {
            val pending = _pendingLimit.value ?: return
            if (SystemClock.elapsedRealtime() < pending.waitEndsAt) return
            _pendingLimit.value = null
            write { dailyLimitStore.setSettings(pending.next) }
        }

        fun dismissPendingLimit() {
            _pendingLimit.value = null
        }

        /**
         * The recap ledgers' real watching time is used once they cover the whole week; until then the
         * history estimate (last position on the last-watched day) stands in. Linked devices' days are added
         * beside it, each device apart; the daily limit still counts this device only.
         */
        private suspend fun measureWeek(
            today: LocalDate,
            zone: ZoneId,
        ): WatchTimeSummary {
            val video = runCatching { videoStats.snapshot() }.getOrNull()
            val ledger =
                video?.let {
                    val music = runCatching { musicBrain.listeningStats() }.getOrDefault(MusicStatsStorage.SerializableStats())
                    val days = RecapAggregates.dailyTime(it, music, today.minusDays((WEEK_DAYS - 1).toLong()), today)
                    summarizeLedgerTime(days, RecapAggregates.videoLedgerStart(it), today)
                }
            val own =
                ledger ?: summarizeWatchTime(
                    viewHistory.getProgressSince(weekStartMillis(today, zone)).map { WatchRecord(it.timestamp, it.position) },
                    today,
                    zone,
                )
            return own.withOtherDevices(
                linkedWatchTime.otherDays().byDevice(),
                context.getString(R.string.settings_watch_time_other_devices),
            )
        }

        private fun timeOf(
            hour: GlowPlayer<Int>,
            minute: GlowPlayer<Int>,
            initial: LocalTime,
        ) = combine(hour, minute) { h, m -> LocalTime.of(h.coerceIn(0, 23), m.coerceIn(0, 59)) }
            .asState(initial)

        private fun scheduleBedtime(
            enabled: Boolean,
            start: LocalTime,
        ) = runCatching {
            if (enabled) {
                ReminderManager.scheduleBedtimeReminder(context, start.hour, start.minute)
            } else {
                ReminderManager.cancelBedtimeReminder(context)
            }
        }.onFailure { Log.w(TAG, "Bedtime reminder could not be scheduled", it) }

        private companion object {
            const val TAG = "WellbeingViewModel"
            const val DEFAULT_BREAK_MINUTES = 30
            val DEFAULT_BEDTIME: LocalTime = LocalTime.of(23, 0)
            val DEFAULT_WAKE: LocalTime = LocalTime.of(7, 0)
        }
    }
