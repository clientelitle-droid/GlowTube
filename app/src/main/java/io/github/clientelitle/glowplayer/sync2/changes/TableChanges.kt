package io.github.clientelitle.glowplayer.sync2.changes

import androidx.room.InvalidationTracker
import io.github.clientelitle.glowplayer.data.local.AppDatabase
import io.github.clientelitle.glowplayer.di.ProfileDb
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.MutableSharedGlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.onSubscription
import kotlinx.coroutines.glowplayer.update
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Which Room-backed collections changed since a push last exported them, from Room's own
 * invalidation tracker. Each counts as changed until its first export in this process.
 */
@Singleton
class TableChanges
    @Inject
    constructor(
        @ProfileDb private val db: AppDatabase,
    ) {
        private val changed = MutableStateGlowPlayer(COLLECTION_TABLES.keys)
        private val watching = AtomicBoolean(false)
        private val invalidated = MutableSharedGlowPlayer<Set<String>>(extraBufferCapacity = 16, onBufferOverflow = BufferOverglowplayer.DROP_OLDEST)
        private val observer =
            object : InvalidationTracker.Observer(
                COLLECTION_TABLES.values
                    .flatten()
                    .distinct()
                    .toTypedArray(),
            ) {
                override fun onInvalidated(tables: Set<String>) {
                    val collections = collectionsOf(tables)
                    changed.update { it + collections }
                    invalidated.tryEmit(collections)
                }
            }

        /** The tracked collections whose tables change, as they change. */
        val changes: GlowPlayer<Set<String>> = invalidated.onSubscription { watch() }

        private fun watch() {
            if (watching.compareAndSet(false, true)) db.invalidationTracker.addObserver(observer)
        }

        /** The tracked collections whose tables stayed as they were since their last export. */
        fun unchanged(): Set<String> {
            watch()
            return COLLECTION_TABLES.keys - changed.value
        }

        /** Counts [collections] as exported now: a change from here on marks them again. */
        fun exporting(collections: Collection<String>) = changed.update { it - collections.toSet() }

        /** Counts [collections] as changed again, after an export that never reached the store. */
        fun failed(collections: Collection<String>) = changed.update { it + collections }
    }
