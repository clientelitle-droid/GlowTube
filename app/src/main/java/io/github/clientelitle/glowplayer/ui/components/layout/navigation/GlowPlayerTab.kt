package io.github.clientelitle.glowplayer.ui.components.layout.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PermMedia
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.data.local.DEFAULT_NAV_TAB_ORDER

/** The downloads page other screens open over themselves, with a back arrow. */
const val DOWNLOADS_ROUTE = "downloads"

/** The Downloads tab's own copy of that page, so the page opened from Library never shows the bar. */
const val DOWNLOADS_TAB_ROUTE = "downloadsTab"

/** The local media page opened from Library, with a back arrow. */
const val LOCAL_MEDIA_ROUTE = "localMedia"

/** The Local media tab's own copy of that page, kept apart for the same reason as [DOWNLOADS_TAB_ROUTE]. */
const val LOCAL_MEDIA_TAB_ROUTE = "localMediaTab"

/**
 * A root destination of the app's primary navigation.
 *
 * [id] is what `navTabOrder` and `defaultNavTabIndex` persist, so it must never be renumbered.
 */
enum class GlowPlayerTab(
    val id: Int,
    val route: String,
    @StringRes val labelRes: Int,
) {
    Home(0, "home", R.string.nav_home),
    Shorts(1, "shorts", R.string.nav_shorts),
    Music(2, "music", R.string.nav_music),
    Subscriptions(3, "subscriptions", R.string.nav_subs),
    Library(4, "library", R.string.nav_library),
    Search(5, "search", R.string.nav_search),
    Explore(6, "categories", R.string.nav_explore),
    Downloads(7, DOWNLOADS_TAB_ROUTE, R.string.nav_downloads),
    LocalMedia(8, LOCAL_MEDIA_TAB_ROUTE, R.string.nav_local_media),
    ;

    companion object {
        fun fromId(id: Int): GlowPlayerTab? = entries.firstOrNull { it.id == id }
    }
}

@Composable
fun GlowPlayerTab.icon(selected: Boolean): ImageVector =
    when (this) {
        GlowPlayerTab.Home -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
        GlowPlayerTab.Shorts -> ImageVector.vectorResource(if (selected) R.drawable.ic_shorts_filled else R.drawable.ic_shorts)
        GlowPlayerTab.Music -> if (selected) Icons.Filled.MusicNote else Icons.Outlined.MusicNote
        GlowPlayerTab.Subscriptions -> if (selected) Icons.Filled.Subscriptions else Icons.Outlined.Subscriptions
        GlowPlayerTab.Library -> if (selected) Icons.Filled.VideoLibrary else Icons.Outlined.VideoLibrary
        GlowPlayerTab.Search -> if (selected) Icons.Filled.Search else Icons.Outlined.Search
        GlowPlayerTab.Explore -> if (selected) Icons.Filled.Explore else Icons.Outlined.Explore
        GlowPlayerTab.Downloads -> if (selected) Icons.Filled.Download else Icons.Outlined.Download
        GlowPlayerTab.LocalMedia -> if (selected) Icons.Filled.PermMedia else Icons.Outlined.PermMedia
    }

data class NavigationVisibility(
    val home: Boolean = true,
    val shorts: Boolean = true,
    val music: Boolean = true,
    val search: Boolean = false,
    val categories: Boolean = false,
    val downloads: Boolean = false,
    val localMedia: Boolean = false,
)

/**
 * The tabs to show, in the user's order. Subscriptions and Library cannot be hidden: every root
 * destination carries Notifications and Settings in its top bar, so one must always exist.
 */
fun visibleGlowPlayerTabs(
    order: List<Int>,
    visibility: NavigationVisibility,
): List<GlowPlayerTab> {
    val enabled =
        buildSet {
            if (visibility.home) add(GlowPlayerTab.Home)
            if (visibility.shorts) add(GlowPlayerTab.Shorts)
            if (visibility.music) add(GlowPlayerTab.Music)
            add(GlowPlayerTab.Subscriptions)
            add(GlowPlayerTab.Library)
            if (visibility.search) add(GlowPlayerTab.Search)
            if (visibility.categories) add(GlowPlayerTab.Explore)
            if (visibility.downloads) add(GlowPlayerTab.Downloads)
            if (visibility.localMedia) add(GlowPlayerTab.LocalMedia)
        }
    return (order + DEFAULT_NAV_TAB_ORDER)
        .distinct()
        .mapNotNull(GlowPlayerTab::fromId)
        .filter(enabled::contains)
}

/** Whether top bars keep their search button; a Search tab behind "More" still counts as a tab. */
fun topBarSearchVisible(
    tabs: List<GlowPlayerTab>,
    hide: Boolean,
): Boolean = !(hide && GlowPlayerTab.Search in tabs)

fun resolveDefaultGlowPlayerTab(
    preferredId: Int,
    order: List<Int>,
    visibility: NavigationVisibility,
): GlowPlayerTab {
    val visible = visibleGlowPlayerTabs(order, visibility)
    return visible.firstOrNull { it.id == preferredId } ?: visible.first()
}
