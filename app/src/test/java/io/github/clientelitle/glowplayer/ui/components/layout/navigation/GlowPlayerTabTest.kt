package io.github.clientelitle.glowplayer.ui.components.layout.navigation

import io.github.clientelitle.glowplayer.data.local.DEFAULT_NAV_TAB_ORDER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlowPlayerTabTest {
    @Test
    fun hiddenHomeFallsBackToFirstVisibleDestination() {
        val visibility = NavigationVisibility(home = false, shorts = false, music = false)

        val resolved =
            resolveDefaultGlowPlayerTab(
                preferredId = GlowPlayerTab.Home.id,
                order = listOf(0, 4, 3, 1, 2, 5, 6),
                visibility = visibility,
            )

        assertEquals(GlowPlayerTab.Library, resolved)
        assertFalse(visibleGlowPlayerTabs(listOf(0, 4, 3), visibility).contains(GlowPlayerTab.Home))
    }

    @Test
    fun reEnabledHomeRestoresAHomeDefault() {
        val resolved =
            resolveDefaultGlowPlayerTab(
                preferredId = GlowPlayerTab.Home.id,
                order = listOf(3, 0, 4),
                visibility = NavigationVisibility(home = true),
            )

        assertEquals(GlowPlayerTab.Home, resolved)
    }

    @Test
    fun tabsFollowTheSavedOrder() {
        val tabs =
            visibleGlowPlayerTabs(
                order = listOf(4, 3, 2, 1, 0),
                visibility = NavigationVisibility(),
            )

        assertEquals(
            listOf(GlowPlayerTab.Library, GlowPlayerTab.Subscriptions, GlowPlayerTab.Music, GlowPlayerTab.Shorts, GlowPlayerTab.Home),
            tabs,
        )
    }

    @Test
    fun aSavedOrderMissingNewerTabsAppendsThemInDefaultOrder() {
        val tabs =
            visibleGlowPlayerTabs(
                order = listOf(3, 0),
                visibility = NavigationVisibility(search = true, categories = true),
            )

        assertEquals(
            listOf(
                GlowPlayerTab.Subscriptions,
                GlowPlayerTab.Home,
                GlowPlayerTab.Shorts,
                GlowPlayerTab.Music,
                GlowPlayerTab.Library,
                GlowPlayerTab.Search,
                GlowPlayerTab.Explore,
            ),
            tabs,
        )
    }

    @Test
    fun unknownPersistedIdsAreIgnored() {
        val tabs = visibleGlowPlayerTabs(order = listOf(42, 4, -1, 3), visibility = NavigationVisibility())

        assertEquals(GlowPlayerTab.Library, tabs.first())
        assertEquals(tabs.distinct(), tabs)
    }

    @Test
    fun persistedIdsNeverChange() {
        assertEquals(DEFAULT_NAV_TAB_ORDER, GlowPlayerTab.entries.map(GlowPlayerTab::id))
        GlowPlayerTab.entries.forEach { tab -> assertEquals(tab, GlowPlayerTab.fromId(tab.id)) }
    }

    /**
     * Settings and Notifications live in the top bar of every root destination, which only works if
     * a root destination always exists. Subscriptions and Library are unconditional in
     * [visibleGlowPlayerTabs]; this pins that down so hiding tabs can never orphan those screens.
     */
    @Test
    fun everyVisibilityCombinationKeepsAnUnhideableRootDestination() {
        val orders =
            listOf(
                DEFAULT_NAV_TAB_ORDER,
                listOf(6, 5, 4, 3, 2, 1, 0),
                listOf(4, 3),
                emptyList(),
            )

        for (bits in 0 until 32) {
            val visibility =
                NavigationVisibility(
                    home = bits and 1 != 0,
                    shorts = bits and 2 != 0,
                    music = bits and 4 != 0,
                    search = bits and 8 != 0,
                    categories = bits and 16 != 0,
                )

            for (order in orders) {
                val visible = visibleGlowPlayerTabs(order, visibility)
                assertTrue(
                    "no unhideable root destination for $visibility / $order",
                    visible.contains(GlowPlayerTab.Subscriptions) || visible.contains(GlowPlayerTab.Library),
                )

                val resolved = resolveDefaultGlowPlayerTab(GlowPlayerTab.Home.id, order, visibility)
                assertTrue(
                    "resolved default $resolved is not visible for $visibility / $order",
                    visible.contains(resolved),
                )
            }
        }
    }

    @Test
    fun theDownloadsTabIsOffUntilTurnedOn() {
        assertFalse(GlowPlayerTab.Downloads in visibleGlowPlayerTabs(DEFAULT_NAV_TAB_ORDER, NavigationVisibility()))
        assertEquals(
            GlowPlayerTab.Downloads,
            visibleGlowPlayerTabs(listOf(3, 0), NavigationVisibility(downloads = true)).last(),
        )
    }

    @Test
    fun theLocalMediaTabJoinsAnOldSavedOrderAtTheEndOnlyWhenTurnedOn() {
        val savedBeforeTheTab = listOf(7, 6, 5, 4, 3, 2, 1, 0)

        assertFalse(GlowPlayerTab.LocalMedia in visibleGlowPlayerTabs(savedBeforeTheTab, NavigationVisibility()))
        assertEquals(
            GlowPlayerTab.LocalMedia,
            visibleGlowPlayerTabs(savedBeforeTheTab, NavigationVisibility(localMedia = true)).last(),
        )
    }

    @Test
    fun topBarSearchHidesOnlyWhenAskedAndSearchIsATab() {
        val withSearch = listOf(GlowPlayerTab.Home, GlowPlayerTab.Subscriptions, GlowPlayerTab.Search)
        val withoutSearch = listOf(GlowPlayerTab.Home, GlowPlayerTab.Subscriptions)

        assertFalse(topBarSearchVisible(withSearch, hide = true))
        assertTrue(topBarSearchVisible(withSearch, hide = false))
        assertTrue(topBarSearchVisible(withoutSearch, hide = true))
        assertTrue(topBarSearchVisible(withoutSearch, hide = false))
    }

    @Test
    fun aSearchTabBehindMoreStillHidesTheTopBarSearch() {
        val tabs = GlowPlayerTab.entries.toList()
        val (shown, overflow) = splitTabsForOverflow(tabs, capacity = 5)

        assertFalse(GlowPlayerTab.Search in shown)
        assertTrue(GlowPlayerTab.Search in overflow)
        assertFalse(topBarSearchVisible(tabs, hide = true))
    }
}
