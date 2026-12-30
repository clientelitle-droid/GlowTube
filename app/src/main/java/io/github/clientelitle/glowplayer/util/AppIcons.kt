package io.github.clientelitle.glowplayer.util

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.clientelitle.glowplayer.R

/** Glow Player launcher icon choices. Legacy aliases remain in the manifest only for safe fallback. */
data class LauncherIcon(
    val suffix: String,
    @StringRes val nameRes: Int,
    @DrawableRes val iconRes: Int,
)

object AppIcons {
    const val NAMESPACE = "io.github.clientelitle.glowplayer"
    const val DEFAULT_SUFFIX = ".IconGlowPlayerRed"

    // Keep the picker focused on Glow Player artwork; all three options use original Glow Teddy art.
    val ALL: List<LauncherIcon> =
        listOf(
            LauncherIcon(".IconGlowPlayerRed", R.string.icon_name_glowplayer_red, R.mipmap.ic_launcher),
            LauncherIcon(".IconAmoled", R.string.icon_name_amoled, R.mipmap.ic_launcher_amoled),
            LauncherIcon(".IconMonochrome", R.string.icon_name_monochrome, R.mipmap.ic_launcher_monochrome),
        )

    val ALL_SUFFIXES: List<String> = ALL.map { it.suffix }

    fun icon(suffix: String): LauncherIcon = ALL.firstOrNull { it.suffix == suffix } ?: ALL.first { it.suffix == DEFAULT_SUFFIX }
}
