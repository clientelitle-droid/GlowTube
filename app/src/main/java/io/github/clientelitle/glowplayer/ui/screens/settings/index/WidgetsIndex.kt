package io.github.clientelitle.glowplayer.ui.screens.settings.index

import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.ui.components.settings.SettingEntry
import io.github.clientelitle.glowplayer.ui.components.settings.SettingsDestination
import io.github.clientelitle.glowplayer.widget.core.FlowWidgetEntry
import io.github.clientelitle.glowplayer.widget.core.FlowWidgets

internal object WidgetsIndex {
    fun entryFor(widget: FlowWidgetEntry) =
        SettingEntry(
            key = "widgets.${widget.id}",
            title = widget.label,
            summary = widget.description,
            section = R.string.settings_widgets_add_header,
            keywords = R.string.settings_keywords_widgets,
            destination = SettingsDestination.WIDGETS,
        )

    val all = FlowWidgets.catalog.map(::entryFor)
}
