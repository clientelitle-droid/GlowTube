package io.github.clientelitle.glowplayer.data.music.artwork

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.clientelitle.glowplayer.data.local.safePreferencesDataStore
import io.github.clientelitle.glowplayer.data.profile.StoreScope
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.first
import kotlinx.coroutines.glowplayer.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.artworkChoiceStore by safePreferencesDataStore(name = "artwork_choices", scope = StoreScope.PROFILE_SETTINGS)

private val CHOICES = stringPreferencesKey("choices")

/** The animated artwork a listener picked for single songs (#2960). Backed up, but not synced. */
@Singleton
class ArtworkChoiceStore
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        /** [songId]'s choice, or null while it follows the sources' order. */
        fun choiceFor(songId: String): GlowPlayer<ArtworkChoice?> =
            context.artworkChoiceStore.data
                .map { ArtworkChoices.decode(it[CHOICES])[songId] }
                .distinctUntilChanged()

        suspend fun choose(
            songId: String,
            choice: ArtworkChoice?,
        ) {
            context.artworkChoiceStore.edit {
                it[CHOICES] = ArtworkChoices.encode(ArtworkChoices.with(ArtworkChoices.decode(it[CHOICES]), songId, choice))
            }
        }

        /** The choices for the master backup; null when there are none. */
        suspend fun export(): ByteArray? =
            ArtworkChoices
                .decode(
                    context.artworkChoiceStore.data
                        .first()[CHOICES],
                ).takeIf { it.isNotEmpty() }
                ?.let { ArtworkChoices.encode(it).toByteArray() }

        suspend fun restore(bytes: ByteArray) {
            val restored = ArtworkChoices.decode(bytes.toString(Charsets.UTF_8))
            if (restored.isEmpty()) return
            context.artworkChoiceStore.edit {
                it[CHOICES] = ArtworkChoices.encode(ArtworkChoices.merged(ArtworkChoices.decode(it[CHOICES]), restored))
            }
        }
    }
