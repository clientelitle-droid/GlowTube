package io.github.clientelitle.glowplayer.data.localmedia

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.GlowPlayerPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.channelGlowPlayer
import kotlinx.coroutines.glowplayer.debounce
import kotlinx.coroutines.glowplayer.filterNotNull
import kotlinx.coroutines.glowplayer.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "LocalLibraryLoader"

/** Where the loader reads the device's media from; MediaStore in the app, a fake in tests. */
internal interface LocalMediaSource {
    /** Reads everything; may throw. */
    suspend fun read(): LocalLibrary

    /** A number that changes whenever the media changed, or null when the platform has none. */
    fun generation(): Long?

    /** Emits whenever a file was added, changed or removed, for as long as it is collected. */
    fun changes(): GlowPlayer<Unit>

    /** [read] finished with the slower work that can follow the first look; may throw. */
    suspend fun complete(read: LocalLibrary): LocalLibrary = read

    /** Brings the platform's index up to date with the files before a refresh reads it; may throw. */
    suspend fun reindex() = Unit
}

/**
 * Keeps the last read of [source] and reads again on open, on reported changes and on [refresh].
 * Every read runs under one lock and publishes into one state, so a refresh always ends, and clears
 * [refreshing], whether or not a screen is collecting when it finishes. Each good read is published
 * at once and again when [LocalMediaSource.complete] finishes with it, unless a newer read came first.
 */
@OptIn(GlowPlayerPreview::class)
internal class LocalLibraryLoader(
    private val source: LocalMediaSource,
    private val scope: CoroutineScope,
    changeDebounceMs: Long,
    stopTimeoutMs: Long,
) {
    private val lock = Mutex()
    private val latest = MutableStateGlowPlayer<LocalLibrary?>(null)
    private var lastGood: LocalLibrary? = null
    private var lastGoodGeneration: Long? = null
    private var refreshJob: Job? = null
    private var completion: Job? = null

    private val _refreshing = MutableStateGlowPlayer(false)
    val refreshing: StateGlowPlayer<Boolean> = _refreshing.asStateGlowPlayer()

    val library: GlowPlayer<LocalLibrary> =
        channelGlowPlayer {
            launch { reload(force = false) }
            launch { source.changes().debounce(changeDebounceMs).collect { reload(force = true) } }
            launch { latest.filterNotNull().collect { send(it) } }
            awaitClose()
        }.shareIn(scope, SharingStarted.WhileSubscribed(stopTimeoutMs, replayExpirationMillis = 0), replay = 1)

    /** Reads the device again without asking it to index anything, for a change in what is read. */
    fun readAgain() {
        scope.launch { reload(force = true) }
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        _refreshing.value = true
        refreshJob =
            scope.launch {
                try {
                    reindex()
                    reload(force = true)
                } finally {
                    _refreshing.value = false
                }
            }
    }

    private suspend fun reindex() {
        try {
            source.reindex()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Indexing the media library again failed", e)
        }
    }

    private suspend fun reload(force: Boolean) =
        lock.withLock {
            val generation = runCatching { source.generation() }.getOrNull()
            val previous = lastGood
            if (!force && previous != null && generation != null && generation == lastGoodGeneration) {
                latest.value = previous
                return@withLock
            }
            val loaded =
                try {
                    source.read()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Reading the media library failed", e)
                    LocalLibrary(failed = true)
                }
            if (!loaded.failed) {
                lastGood = loaded
                lastGoodGeneration = generation
                complete(loaded)
            }
            latest.value = loaded
        }

    private fun complete(read: LocalLibrary) {
        completion?.cancel()
        completion =
            scope.launch {
                val completed =
                    try {
                        source.complete(read)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Completing the media library failed", e)
                        return@launch
                    }
                lock.withLock {
                    if (lastGood !== read) return@withLock
                    lastGood = completed
                    if (latest.value === read) latest.value = completed
                }
            }
    }
}
