/*
 * Copyright (C) 2025-2026 GlowPlayer | A-EDev
 *
 * This file is part of GlowPlayer (https://github.com/GlowPlayer-Tube/GlowPlayer).
 */

package io.github.clientelitle.glowplayer.ui.screens.home

import com.google.common.truth.Truth.assertThat
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.local.SubscriptionRepository
import io.github.clientelitle.glowplayer.data.model.Video
import io.github.clientelitle.glowplayer.data.recommendation.FeedExclusions
import io.github.clientelitle.glowplayer.data.recommendation.GlowPlayerNeuroEngine
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.glowplayer.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test

/** Home's own filters let a blocked topic's video through when the viewer subscribes to its channel (#907). */
class HomeFeedSessionSparingTest {
    @Before
    fun setUp() {
        mockkObject(GlowPlayerNeuroEngine.Companion)
        coEvery { GlowPlayerNeuroEngine.feedExclusions() } returns FeedExclusions(blockedText = { title, _ -> "news" in title.lowercase() })
    }

    @After
    fun tearDown() {
        unmockkObject(GlowPlayerNeuroEngine.Companion)
    }

    private fun session(subscriptionsOnHome: Boolean): HomeFeedSession {
        val subscriptions: SubscriptionRepository = mockk { coEvery { getAllSubscriptionIds() } returns setOf("subscribed") }
        val preferences: PlayerPreferences = mockk { every { homeSubscriptionsEnabled } returns flowOf(subscriptionsOnHome) }
        return HomeFeedSession(subscriptions, preferences, mockk(relaxed = true))
    }

    private fun video(channelId: String) =
        Video(
            id = "video-$channelId",
            title = "Kettle news of the week",
            channelName = "Channel $channelId",
            channelId = channelId,
            thumbnailUrl = "",
            duration = 600,
            viewCount = 0L,
            uploadDate = "",
        )

    @Test
    fun `a subscribed channel's video with a blocked word passes Home's filters`() =
        runBlocking<Unit> {
            val exclusions = session(subscriptionsOnHome = true).feedExclusions()

            assertThat(exclusions.hidesFromRecommendations(video("subscribed"))).isFalse()
            assertThat(exclusions.hidesFromRecommendations(video("stranger"))).isTrue()
        }

    @Test
    fun `the restored feed uses the same filters`() =
        runBlocking<Unit> {
            val filters = session(subscriptionsOnHome = true).cacheFilters()

            assertThat(filters.exclusions.hidesFromRecommendations(video("subscribed"))).isFalse()
            assertThat(filters.exclusions.hidesFromRecommendations(video("stranger"))).isTrue()
        }

    @Test
    fun `with subscriptions kept off Home the channel stays hidden`() =
        runBlocking<Unit> {
            val exclusions = session(subscriptionsOnHome = false).feedExclusions()

            assertThat(exclusions.hidesFromRecommendations(video("subscribed"))).isTrue()
        }
}
