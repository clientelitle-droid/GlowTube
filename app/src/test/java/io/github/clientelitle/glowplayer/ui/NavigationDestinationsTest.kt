package io.github.clientelitle.glowplayer.ui

import io.github.clientelitle.glowplayer.ui.components.layout.navigation.GlowPlayerTab
import io.github.clientelitle.glowplayer.ui.components.layout.navigation.NavigationVisibility
import io.github.clientelitle.glowplayer.ui.components.layout.navigation.visibleGlowPlayerTabs
import io.github.clientelitle.glowplayer.ui.screens.update.UPDATE_ROUTE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationDestinationsTest {
    @Test
    fun tabRootsMapToTheirTab() {
        GlowPlayerTab.entries.filter { it != GlowPlayerTab.Shorts }.forEach { tab ->
            assertEquals(tab, flowTabForDestination(tab.route, shortsSourceArg = null))
        }
    }

    @Test
    fun onlyTheShortsFeedIsTheShortsTab() {
        assertEquals(GlowPlayerTab.Shorts, flowTabForDestination(SHORTS_ROUTE_PATTERN, shortsSourceArg = null))
        assertEquals(GlowPlayerTab.Shorts, flowTabForDestination(SHORTS_ROUTE_PATTERN, shortsSourceArg = "feed"))
        assertNull(flowTabForDestination(SHORTS_ROUTE_PATTERN, shortsSourceArg = "feed:dQw4w9WgXcQ"))
        assertNull(flowTabForDestination(SHORTS_ROUTE_PATTERN, shortsSourceArg = "saved:"))
    }

    @Test
    fun aVideoOpenedFromShortsPlaysOverTheFirstOtherTab() {
        assertEquals(GlowPlayerTab.Music, exitTab(listOf(GlowPlayerTab.Shorts, GlowPlayerTab.Music, GlowPlayerTab.Library), GlowPlayerTab.Shorts))
        assertEquals(GlowPlayerTab.Home, exitTab(listOf(GlowPlayerTab.Home, GlowPlayerTab.Shorts), GlowPlayerTab.Shorts))
        assertEquals(GlowPlayerTab.Home, exitTab(listOf(GlowPlayerTab.Shorts), GlowPlayerTab.Shorts))
        assertEquals(GlowPlayerTab.Home, exitTab(emptyList(), GlowPlayerTab.Shorts))
    }

    @Test
    fun backFromSearchAsTheOpeningTabLandsOnAVisibleTab() {
        val homeHidden =
            visibleGlowPlayerTabs(listOf(5, 0, 3, 4), NavigationVisibility(home = false, shorts = false, music = false, search = true))
        assertEquals(GlowPlayerTab.Search, homeHidden.first())
        assertEquals(GlowPlayerTab.Subscriptions, exitTab(homeHidden, GlowPlayerTab.Search))
    }

    @Test
    fun detailScreensAreNotTabRoots() {
        listOf("settings", "settings/content", "playlists", "playlist/{playlistId}", "onboarding", null).forEach { route ->
            assertNull(flowTabForDestination(route, shortsSourceArg = null))
        }
    }

    @Test
    fun routesFromOutsideTheGraphResolveToTheirTab() {
        assertEquals(GlowPlayerTab.Search, flowTabForRoute("search", downloadsTab = false))
        assertEquals(GlowPlayerTab.Music, flowTabForRoute("music", downloadsTab = false))
        listOf("downloads", "history", "musicRecognize", "musicPlayer/abc", "settings").forEach { route ->
            assertNull(flowTabForRoute(route, downloadsTab = false))
        }
    }

    @Test
    fun theDownloadsPageOpensAsTheTabOnlyWhenTheBarHasIt() {
        assertEquals(GlowPlayerTab.Downloads, flowTabForRoute("downloads", downloadsTab = true))
        assertNull(flowTabForRoute("downloads", downloadsTab = false))
        assertNull(flowTabForDestination("downloads", shortsSourceArg = null))
    }

    @Test
    fun theLocalMediaPageOpensAsTheTabOnlyWhenTheBarHasIt() {
        assertEquals(GlowPlayerTab.LocalMedia, flowTabForRoute("localMedia", downloadsTab = false, localMediaTab = true))
        assertNull(flowTabForRoute("localMedia", downloadsTab = true, localMediaTab = false))
        assertEquals(GlowPlayerTab.LocalMedia, flowTabForDestination("localMediaTab", shortsSourceArg = null))
        assertNull(flowTabForDestination("localMedia", shortsSourceArg = null))
    }

    @Test
    fun searchIsTheOnlyTabWithoutTheBar() {
        GlowPlayerTab.entries.forEach { tab -> assertEquals(tab != GlowPlayerTab.Search, tab.showsNavigationBar()) }
        assertFalse((null as GlowPlayerTab?).showsNavigationBar())
        assertTrue(GlowPlayerTab.Home.showsNavigationBar())
    }

    @Test
    fun theSwitchPutsTheBarOnSearchOnly() {
        GlowPlayerTab.entries.forEach { tab -> assertTrue(tab.showsNavigationBar(onSearch = true)) }
        assertFalse((null as GlowPlayerTab?).showsNavigationBar(onSearch = true))
    }

    @Test
    fun onlyChannelIdsAreBrowsedDirectly() {
        assertEquals("UCXuqSBlHAE6Xw-yeJA0Tunw", youtubeChannelBrowseId("UCXuqSBlHAE6Xw-yeJA0Tunw"))
        assertEquals("UCXuqSBlHAE6Xw-yeJA0Tunw", youtubeChannelBrowseId("https://m.youtube.com/channel/UCXuqSBlHAE6Xw-yeJA0Tunw?si=abc"))
        assertNull(youtubeChannelBrowseId("@LinusTechTips"))
        assertNull(youtubeChannelBrowseId("https://www.youtube.com/@LinusTechTips"))
        assertNull(youtubeChannelBrowseId("https://www.youtube.com/c/LinusTechTips"))
        assertNull(youtubeChannelBrowseId(" "))
    }

    @Test
    fun channelHandlesUseHandleUrls() {
        assertEquals("https://www.youtube.com/@flow", youtubeChannelUrl("@flow"))
        assertEquals("https://www.youtube.com/@flow", youtubeChannelUrl("flow"))
        assertEquals(
            "https://www.youtube.com/channel/UC123",
            youtubeChannelUrl("UC123"),
        )
    }

    @Test
    fun malformedHandleChannelUrlsAreRepaired() {
        assertEquals(
            "https://www.youtube.com/@flow",
            youtubeChannelUrl("https://youtube.com/channel/@flow"),
        )
        assertEquals(
            "https://www.youtube.com/@flow",
            youtubeChannelUrl("https://m.youtube.com/@flow/videos"),
        )
    }

    @Test
    fun channelRoutesEncodeCanonicalUrls() {
        assertEquals(
            "channel?url=https%3A%2F%2Fwww.youtube.com%2F%40flow",
            youtubeChannelRoute("@flow"),
        )
    }

    @Test
    fun aTabTappedOnSearchOpenedAsAPageLeavesSearchFirst() {
        GlowPlayerTab.entries.filter { it != GlowPlayerTab.Search }.forEach { tapped ->
            assertEquals(
                TabTap.LEAVE_SEARCH,
                tabTapAction(tapped, GlowPlayerTab.Search, ownerTab = GlowPlayerTab.Home, searchIsTab = false, startTab = GlowPlayerTab.Home),
            )
        }
    }

    @Test
    fun withASearchTabInTheBarOtherTabsSwitchAndKeepItsResults() {
        assertEquals(
            TabTap.SWITCH,
            tabTapAction(GlowPlayerTab.Music, GlowPlayerTab.Search, ownerTab = GlowPlayerTab.Search, searchIsTab = true, startTab = GlowPlayerTab.Home),
        )
        assertEquals(
            TabTap.SCROLL_TO_TOP,
            tabTapAction(GlowPlayerTab.Search, GlowPlayerTab.Search, ownerTab = GlowPlayerTab.Search, searchIsTab = true, startTab = GlowPlayerTab.Home),
        )
    }

    @Test
    fun theStartTabLeavesTheSearchTabLikeBack() {
        assertEquals(
            TabTap.LEAVE_SEARCH,
            tabTapAction(GlowPlayerTab.Home, GlowPlayerTab.Search, ownerTab = GlowPlayerTab.Search, searchIsTab = true, startTab = GlowPlayerTab.Home),
        )
        assertEquals(
            TabTap.LEAVE_SEARCH,
            tabTapAction(GlowPlayerTab.Music, GlowPlayerTab.Search, ownerTab = GlowPlayerTab.Search, searchIsTab = true, startTab = GlowPlayerTab.Music),
        )
        assertEquals(
            TabTap.SCROLL_TO_TOP,
            tabTapAction(GlowPlayerTab.Search, GlowPlayerTab.Search, ownerTab = GlowPlayerTab.Search, searchIsTab = true, startTab = GlowPlayerTab.Search),
        )
    }

    @Test
    fun theTabAlreadyOnItsFirstScreenScrollsToTheTop() {
        assertEquals(
            TabTap.SCROLL_TO_TOP,
            tabTapAction(GlowPlayerTab.Home, GlowPlayerTab.Home, ownerTab = GlowPlayerTab.Home, searchIsTab = false, startTab = GlowPlayerTab.Home),
        )
        assertEquals(
            TabTap.SCROLL_TO_TOP,
            tabTapAction(GlowPlayerTab.Music, GlowPlayerTab.Music, ownerTab = GlowPlayerTab.Music, searchIsTab = true, startTab = GlowPlayerTab.Home),
        )
    }

    @Test
    fun theOwningTabOnAPageInsideItGoesBackToItsFirstScreen() {
        assertEquals(
            TabTap.POP_TO_ROOT,
            tabTapAction(GlowPlayerTab.Home, currentTab = null, ownerTab = GlowPlayerTab.Home, searchIsTab = false, startTab = GlowPlayerTab.Home),
        )
        assertEquals(
            TabTap.SWITCH,
            tabTapAction(GlowPlayerTab.Music, currentTab = null, ownerTab = GlowPlayerTab.Home, searchIsTab = false, startTab = GlowPlayerTab.Home),
        )
    }

    @Test
    fun anotherTabSwitches() {
        assertEquals(
            TabTap.SWITCH,
            tabTapAction(GlowPlayerTab.Music, GlowPlayerTab.Home, ownerTab = GlowPlayerTab.Home, searchIsTab = false, startTab = GlowPlayerTab.Home),
        )
    }

    @Test
    fun innerPagesKeepTheBarOnlyWhenAskedFor() {
        assertTrue(navigationBarShown(null, "channel?url={channelUrl}", onSearch = false, onInnerPages = true))
        assertTrue(navigationBarShown(null, MUSIC_ARTIST_ROUTE_PATTERN, onSearch = false, onInnerPages = true))
        assertFalse(navigationBarShown(null, "channel?url={channelUrl}", onSearch = false, onInnerPages = false))
    }

    @Test
    fun settingsPlayersAndFullScreenGlowPlayersNeverGetTheBar() {
        listOf("settings?target={target}", EQUALIZER_ROUTE, UPDATE_ROUTE, MUSIC_PLAYER_ROUTE_PATTERN, "player/{videoId}", "onboarding")
            .forEach { route -> assertFalse(route, navigationBarShown(null, route, onSearch = true, onInnerPages = true)) }
    }

    @Test
    fun tabRootsAndSearchKeepTheirOwnRules() {
        assertTrue(navigationBarShown(GlowPlayerTab.Home, "home", onSearch = false, onInnerPages = false))
        assertFalse(navigationBarShown(GlowPlayerTab.Search, "search", onSearch = false, onInnerPages = true))
        assertTrue(navigationBarShown(GlowPlayerTab.Search, "search", onSearch = true, onInnerPages = false))
    }

    @Test
    fun everySearchPageIsTheSearchTab() {
        assertEquals(
            GlowPlayerTab.Search,
            flowTabForDestination(io.github.clientelitle.glowplayer.ui.screens.search.SEARCH_ROUTE_PATTERN, shortsSourceArg = null),
        )
    }

    @Test
    fun aTabBroughtBackWithAPageOnTopStillOwnsIt() {
        val tabs = listOf(GlowPlayerTab.Home, GlowPlayerTab.Explore, GlowPlayerTab.Music)
        val homeRoute = flowTabForDestination(GlowPlayerTab.Home.route, null)
        val exploreRoute = flowTabForDestination(GlowPlayerTab.Explore.route, null)
        val channel = flowTabForDestination("channel?url={channelUrl}", null)

        assertEquals(GlowPlayerTab.Home, ownerTab(listOf(homeRoute, channel), tabs))
        assertEquals(GlowPlayerTab.Explore, ownerTab(listOf(homeRoute, exploreRoute, channel), tabs))
        assertEquals(GlowPlayerTab.Explore, ownerTab(listOf(homeRoute, exploreRoute, channel, channel), tabs))
    }

    @Test
    fun aSearchPageBelongsToTheTabUnderItUnlessSearchIsATab() {
        val stack = listOf(GlowPlayerTab.Home, GlowPlayerTab.Explore, GlowPlayerTab.Search)

        assertEquals(GlowPlayerTab.Explore, ownerTab(stack, listOf(GlowPlayerTab.Home, GlowPlayerTab.Explore)))
        assertEquals(GlowPlayerTab.Search, ownerTab(stack, listOf(GlowPlayerTab.Home, GlowPlayerTab.Explore, GlowPlayerTab.Search)))
    }

    @Test
    fun aStackWithNoVisibleTabHasNoOwner() {
        assertNull(ownerTab(listOf(null, GlowPlayerTab.Home), listOf(GlowPlayerTab.Music)))
    }

    @Test
    fun onlyATabsOwnFirstScreenIsLit() {
        val tabs = listOf(GlowPlayerTab.Home, GlowPlayerTab.Explore)

        assertEquals(GlowPlayerTab.Home, highlightedTab(GlowPlayerTab.Home, tabs))
        assertNull(highlightedTab(currentTab = null, tabs))
        assertNull(highlightedTab(GlowPlayerTab.Search, tabs))
    }

    @Test
    fun tappingTheOwnerOnARestoredPageGoesToItsFirstScreen() {
        val owner = ownerTab(listOf(GlowPlayerTab.Home, null), listOf(GlowPlayerTab.Home, GlowPlayerTab.Explore)) ?: GlowPlayerTab.Home

        assertEquals(
            TabTap.POP_TO_ROOT,
            tabTapAction(GlowPlayerTab.Home, currentTab = null, ownerTab = owner, searchIsTab = false, startTab = GlowPlayerTab.Home),
        )
    }
}
