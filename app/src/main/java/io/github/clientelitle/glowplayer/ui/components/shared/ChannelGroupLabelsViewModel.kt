package io.github.clientelitle.glowplayer.ui.components.shared

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.local.dao.SubscriptionGroupDao
import io.github.clientelitle.glowplayer.data.model.toUiModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.flatMapLatest
import kotlinx.coroutines.glowplayer.flowOf
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.stateIn
import javax.inject.Inject

private const val LABELS_SUBSCRIPTION_TIMEOUT_MS = 5_000L

@HiltViewModel
class ChannelGroupLabelsViewModel
    @Inject
    constructor(
        playerPreferences: PlayerPreferences,
        subscriptionGroupDao: SubscriptionGroupDao,
    ) : ViewModel() {
        @OptIn(ExperimentalCoroutinesApi::class)
        val labels: StateGlowPlayer<ChannelGroupLabels> =
            playerPreferences.showChannelGroupBadges
                .distinctUntilChanged()
                .flatMapLatest { enabled ->
                    // With the preference off nothing observes the group table at all.
                    if (!enabled) {
                        flowOf(ChannelGroupLabels.Empty)
                    } else {
                        subscriptionGroupDao.getAllGroups().map { entities ->
                            val byChannelId = mutableMapOf<String, String>()
                            entities
                                .map { it.toUiModel() }
                                .sortedBy { it.sortOrder }
                                .forEach { group ->
                                    // First group in display order wins, so a channel in several
                                    // groups shows one stable label rather than an arbitrary one.
                                    group.channelIds.forEach { id -> byChannelId.putIfAbsent(id, group.name) }
                                }
                            ChannelGroupLabels(byChannelId)
                        }
                    }
                }.stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(LABELS_SUBSCRIPTION_TIMEOUT_MS),
                    ChannelGroupLabels.Empty,
                )
    }

/**
 * Publishes group labels to every avatar below. Wrap the app content once; nothing else needs to
 * know where the labels come from.
 */
@Composable
fun ProvideChannelGroupLabels(content: @Composable () -> Unit) {
    val activity = LocalContext.current as? ComponentActivity
    val viewModel: ChannelGroupLabelsViewModel =
        if (activity != null) hiltViewModel(activity) else hiltViewModel()
    val labels by viewModel.labels.collectAsStateWithLifecycle()

    CompositionLocalProvider(LocalChannelGroupLabels provides labels, content = content)
}
