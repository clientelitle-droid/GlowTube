package io.github.clientelitle.glowplayer.ui.tv.navigation

import com.google.common.truth.Truth.assertThat
import io.github.clientelitle.glowplayer.ui.components.layout.navigation.GlowPlayerTab
import io.github.clientelitle.glowplayer.ui.components.layout.navigation.NavigationVisibility
import org.junit.Test

class TvTabsTest {
    private val allOn = NavigationVisibility(home = true, shorts = true, music = true, search = true, categories = true)

    @Test
    fun `follows the user's order and leaves Shorts and Explore off`() {
        val order = listOf(GlowPlayerTab.Library, GlowPlayerTab.Shorts, GlowPlayerTab.Music, GlowPlayerTab.Explore, GlowPlayerTab.Home).map(GlowPlayerTab::id)

        val tabs = tvNavigation(order, defaultTabId = GlowPlayerTab.Home.id, visibility = allOn).tabs

        assertThat(tabs.take(3)).containsExactly(GlowPlayerTab.Library, GlowPlayerTab.Music, GlowPlayerTab.Home).inOrder()
        assertThat(tabs).containsNoneOf(GlowPlayerTab.Shorts, GlowPlayerTab.Explore)
    }

    @Test
    fun `always shows Search, which TV has nowhere else to put`() {
        val tabs = tvNavigation(emptyList(), GlowPlayerTab.Home.id, NavigationVisibility(search = false)).tabs

        assertThat(tabs).contains(GlowPlayerTab.Search)
    }

    @Test
    fun `hides the tabs the user hid`() {
        val tabs = tvNavigation(emptyList(), GlowPlayerTab.Home.id, NavigationVisibility(home = false, music = false)).tabs

        assertThat(tabs).containsNoneOf(GlowPlayerTab.Home, GlowPlayerTab.Music)
    }

    @Test
    fun `opens on the user's default tab, or the first tab when TV leaves it off`() {
        assertThat(tvNavigation(emptyList(), GlowPlayerTab.Library.id, allOn).startTab).isEqualTo(GlowPlayerTab.Library)

        val fromShorts = tvNavigation(emptyList(), GlowPlayerTab.Shorts.id, allOn)
        assertThat(fromShorts.startTab).isEqualTo(fromShorts.tabs.first())
    }

    @Test
    fun `roots are the tabs plus Settings`() {
        val navigation = tvNavigation(emptyList(), GlowPlayerTab.Home.id, allOn)

        assertThat(navigation.rootRoutes).containsExactlyElementsIn(navigation.tabs.map(GlowPlayerTab::route) + TV_SETTINGS_ROUTE)
    }

    private val navigation = TvNavigation(listOf(GlowPlayerTab.Home, GlowPlayerTab.Music, GlowPlayerTab.Library), startTab = GlowPlayerTab.Home)

    @Test
    fun `a root brought back with a page on top still owns the rail`() {
        val channel = "channel/{channelId}"

        assertThat(navigation.ownerRoot(listOf(null, GlowPlayerTab.Home.route, GlowPlayerTab.Music.route, channel))).isEqualTo(GlowPlayerTab.Music.route)
        assertThat(navigation.ownerRoot(listOf(null, GlowPlayerTab.Home.route, channel))).isEqualTo(GlowPlayerTab.Home.route)
        assertThat(navigation.ownerRoot(listOf(GlowPlayerTab.Home.route, TV_SETTINGS_ROUTE, "settings/page"))).isEqualTo(TV_SETTINGS_ROUTE)
    }

    @Test
    fun `a stack with no root belongs to the start tab`() {
        assertThat(navigation.ownerRoot(listOf(null, "channel/{channelId}"))).isEqualTo(GlowPlayerTab.Home.route)
    }
}
