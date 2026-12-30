package io.github.clientelitle.glowplayer.player

import io.github.clientelitle.glowplayer.innertube.pages.RadioFilter
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.glowplayer.MutableSharedGlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharedGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asSharedGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.update

/**
 * The filters of the running station and which one plays. A pick shows as selected at once and goes
 * to the service, which [confirm]s it when its songs are in, or [revert]s to the one still playing.
 */
internal class MusicRadioTuning {
    private val _filters = MutableStateGlowPlayer<List<RadioFilter>>(emptyList())
    val filters: StateGlowPlayer<List<RadioFilter>> = _filters.asStateGlowPlayer()

    private val _picks = MutableSharedGlowPlayer<RadioFilter>(extraBufferCapacity = 1, onBufferOverflow = BufferOverglowplayer.DROP_OLDEST)
    val picks: SharedGlowPlayer<RadioFilter> = _picks.asSharedGlowPlayer()

    @Volatile
    private var stationId: String? = null

    @Volatile
    private var playingId: String? = null

    /** True while a filter other than the station's own mix plays. */
    val isTuned: Boolean get() = playingId != stationId

    /** A new station's [filters], or none when it has no choice to offer. */
    fun offer(filters: List<RadioFilter>) {
        stationId = filters.firstOrNull { it.selected }?.playlistId
        playingId = stationId
        _filters.value = filters.takeIf { it.size > 1 }.orEmpty()
    }

    fun clear() = offer(emptyList())

    fun pick(filter: RadioFilter) {
        if (_filters.value.none { it.playlistId == filter.playlistId && !it.selected }) return
        select(filter.playlistId)
        _picks.tryEmit(filter)
    }

    fun confirm(filter: RadioFilter) {
        playingId = filter.playlistId
    }

    fun revert() = select(playingId)

    private fun select(playlistId: String?) {
        _filters.update { filters -> filters.map { it.copy(selected = it.playlistId == playlistId) } }
    }
}
