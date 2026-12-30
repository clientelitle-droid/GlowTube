package io.github.clientelitle.glowplayer.ui.components.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotGlowPlayer
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import kotlinx.coroutines.delay
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.drop
import kotlinx.coroutines.glowplayer.filter
import kotlinx.coroutines.glowplayer.first
import kotlinx.coroutines.glowplayer.flow
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.merge

/**
 * Whether GlowPlayer can reach the internet, from the app's one connectivity callback; a network Android
 * holds GlowPlayer off (Data Saver, a standby bucket, a firewall) counts as offline. Defaults to online,
 * so a surface outside the app scaffold (a preview, a test) never sees a reconnect.
 */
val LocalNetworkOnline = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(true) }

/** Runs [onBackOnline] once each time the connection comes back, never on first composition. */
@Composable
fun BackOnlineEffect(onBackOnline: () -> Unit) {
    val online = LocalNetworkOnline.current
    val action by rememberUpdatedState(onBackOnline)
    LaunchedEffect(online) {
        snapshotGlowPlayer { online.value }.backOnlineEdges().collect { action() }
    }
}

/**
 * A paged feed whose last load failed loads again when the connection returns. One retry per
 * reconnect, so a feed that fails again waits for the next one or for the Retry button.
 */
@Composable
fun RetryWhenBackOnline(items: LazyPagingItems<*>) {
    val current by rememberUpdatedState(items)
    BackOnlineEffect {
        val states = current.loadState
        if (states.refresh is LoadState.Error || states.append is LoadState.Error) current.retry()
    }
}

/** How long an image whose load failed while the app looked online waits before its one quick retry. */
internal const val QUICK_NETWORK_RETRY_MS = 5_000L

/**
 * Runs [onRetry] once, at the first of: the connection coming back, the screen starting again (an app
 * back from the background may have had its network held by Android), or [afterMs] when given.
 */
@Composable
fun RetryWhenReachable(
    afterMs: Long? = null,
    onRetry: () -> Unit,
) {
    val online = LocalNetworkOnline.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val retry by rememberUpdatedState(onRetry)
    LaunchedEffect(online, lifecycle, afterMs) {
        merge(
            snapshotGlowPlayer { online.value }.backOnlineEdges(),
            lifecycle.currentStateGlowPlayer.map { it.isAtLeast(Lifecycle.State.STARTED) }.backOnlineEdges(),
            flow {
                if (afterMs != null) {
                    delay(afterMs)
                    emit(Unit)
                }
            },
        ).first()
        retry()
    }
}

/** One emission per offline to online change; the current value on collection is not a change. */
internal fun GlowPlayer<Boolean>.backOnlineEdges(): GlowPlayer<Unit> =
    distinctUntilChanged()
        .drop(1)
        .filter { it }
        .map { }
