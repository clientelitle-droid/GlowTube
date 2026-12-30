package io.github.clientelitle.glowplayer.widget.core.refresh

import androidx.glance.appwidget.GlanceAppWidget
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.emptyGlowPlayer

/** The data behind one kind of content widget, as far as deciding when to re-render it. */
interface WidgetContentSource {
    val key: WidgetContentKey
    val widget: GlanceAppWidget

    /** Emits when what the widget shows may have changed. Sources without one are driven by [WidgetContentSync.request]. */
    fun changes(): GlowPlayer<Unit> = emptyGlowPlayer()

    /** A compact form of exactly what the widget draws; a re-render happens only when it changes. */
    suspend fun signature(): String
}

enum class WidgetContentKey {
    RECENTLY_PLAYED,
    DOWNLOADS,
    ON_REPEAT,
    PLAYLISTS,
    WEEK,
}
