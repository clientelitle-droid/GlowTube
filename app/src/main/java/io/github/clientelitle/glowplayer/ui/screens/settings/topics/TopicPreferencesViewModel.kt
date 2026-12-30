package io.github.clientelitle.glowplayer.ui.screens.settings.topics

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.recommendation.NeuroTopicCatalog
import io.github.clientelitle.glowplayer.data.recommendation.TopicPreferencesRepository
import io.github.clientelitle.glowplayer.ui.screens.settings.SettingsViewModel
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class TopicPreferencesViewModel
    @Inject
    constructor(
        private val repository: TopicPreferencesRepository,
    ) : SettingsViewModel() {
        private val _interests = MutableStateGlowPlayer<Set<String>>(emptySet())
        val interests: StateGlowPlayer<Set<String>> = _interests.asStateGlowPlayer()

        private val _blocked = MutableStateGlowPlayer<Set<String>>(emptySet())
        val blocked: StateGlowPlayer<Set<String>> = _blocked.asStateGlowPlayer()

        /** A topic the user is picking while a block hides it: asked about before it is picked. */
        private val _blockedPick = MutableStateGlowPlayer<String?>(null)
        val blockedPick: StateGlowPlayer<String?> = _blockedPick.asStateGlowPlayer()

        /** Followed topics the catalogue does not list — the ones the user typed in. */
        val catalogueTopics: Set<String> = NeuroTopicCatalog.TOPIC_CATEGORIES.flatMap { it.topics }.toSet()

        init {
            refresh()
        }

        private fun refresh() {
            viewModelScope.launch {
                _interests.value = runCatching { repository.preferredTopics() }.getOrDefault(emptySet())
                _blocked.value = runCatching { repository.blockedTopics() }.getOrDefault(emptySet())
            }
        }

        fun toggleInterest(topic: String) =
            write {
                if (topic in _interests.value) repository.removePreferred(topic) else pick(topic)
                refresh()
            }

        fun addInterest(text: String) =
            write {
                val topic = text.trim()
                if (topic.isNotEmpty()) {
                    pick(topic)
                    refresh()
                }
            }

        private suspend fun pick(topic: String) {
            if (runCatching {
                    repository.isBlocked(
                        topic,
                    )
                }.getOrDefault(false)
            ) {
                _blockedPick.value = topic
            } else {
                repository.addPreferred(topic)
            }
        }

        /** Picks the topic that was asked about; its block stays. */
        fun pickBlocked() =
            write {
                val topic = _blockedPick.value ?: return@write
                _blockedPick.value = null
                repository.addPreferred(topic)
                refresh()
            }

        fun dismissBlockedPick() {
            _blockedPick.value = null
        }

        fun removeInterest(topic: String) =
            write {
                repository.removePreferred(topic)
                refresh()
            }

        /** Blocked topics are matched without case, so they are stored lowercased like the engine does. */
        fun block(text: String) =
            write {
                val topic = text.trim().lowercase(Locale.getDefault())
                if (topic.isNotEmpty()) {
                    repository.addBlocked(topic)
                    refresh()
                }
            }

        fun unblock(topic: String) =
            write {
                repository.removeBlocked(topic)
                refresh()
            }
    }

/** Suggestions still worth offering: those not already blocked, compared the way blocking stores them. */
internal fun unblockedSuggestions(
    suggestions: List<String>,
    blocked: Set<String>,
    locale: Locale = Locale.getDefault(),
): List<String> {
    val blockedKeys = blocked.map { it.lowercase(locale) }.toSet()
    return suggestions.filter { it.lowercase(locale) !in blockedKeys }
}
