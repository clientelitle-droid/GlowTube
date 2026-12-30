package io.github.clientelitle.glowplayer.data.contentfilter

import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.model.Video
import io.github.clientelitle.glowplayer.di.ApplicationScope
import io.github.clientelitle.glowplayer.innertube.pages.renderer.FeedItem
import io.github.clientelitle.glowplayer.innertube.pages.renderer.FeedShelf
import io.github.clientelitle.glowplayer.innertube.pages.renderer.videoOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The "Hide members-only videos" switch (#2575). Held as a value, like the AI channel list's matcher, because
 * the engine builds its exclusions synchronously; screens that page also watch [hides] to reload.
 */
@Singleton
class MembersOnlyFilter(
    enabled: GlowPlayer<Boolean>,
    scope: CoroutineScope,
) {
    @Inject
    constructor(
        preferences: PlayerPreferences,
        @ApplicationScope scope: CoroutineScope,
    ) : this(preferences.hideMembersOnly, scope)

    val hides: StateGlowPlayer<Boolean> = enabled.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, false)

    fun current(): Boolean = hides.value
}

val Video.isMembersOnly: Boolean get() = membersOnlyText != null

fun FeedItem.isMembersOnly(): Boolean = videoOrNull()?.isMembersOnly == true

/** A shelf left with nothing is dropped rather than drawn as an empty header, as for Shorts. */
fun List<FeedShelf>.withoutMembersOnly(): List<FeedShelf> =
    mapNotNull { shelf ->
        val kept = shelf.items.filterNot(FeedItem::isMembersOnly)
        when {
            kept.size == shelf.items.size -> shelf
            kept.isEmpty() -> null
            else -> shelf.copy(items = kept)
        }
    }
