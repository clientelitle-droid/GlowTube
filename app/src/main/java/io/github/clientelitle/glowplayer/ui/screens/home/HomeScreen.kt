package io.github.clientelitle.glowplayer.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.data.local.HomeFeedColumns
import io.github.clientelitle.glowplayer.data.local.HomeViewMode
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.local.VideoHistoryEntry
import io.github.clientelitle.glowplayer.data.model.Video
import io.github.clientelitle.glowplayer.data.shorts.queue.ShortsQueueSource
import io.github.clientelitle.glowplayer.player.DeepGlowPlayerManager
import io.github.clientelitle.glowplayer.ui.OnTabReselected
import io.github.clientelitle.glowplayer.ui.TabScrollEventBus
import io.github.clientelitle.glowplayer.ui.components.layout.LocalGlowPlayerBottomInsets
import io.github.clientelitle.glowplayer.ui.components.layout.floatAboveBottomChrome
import io.github.clientelitle.glowplayer.ui.components.layout.navigation.GlowPlayerTab
import io.github.clientelitle.glowplayer.ui.components.layout.topbar.GlowPlayerScrollAwayLayout
import io.github.clientelitle.glowplayer.ui.components.layout.topbar.GlowPlayerTopBar
import io.github.clientelitle.glowplayer.ui.components.layout.topbar.rememberGlowPlayerScrollAwayState
import io.github.clientelitle.glowplayer.ui.components.rememberFeedGridLayout
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerPullToRefreshBox
import io.github.clientelitle.glowplayer.ui.components.shared.card.LocalVideoCardThumbnailOverlay
import io.github.clientelitle.glowplayer.ui.screens.home.chips.HomeChipRow
import io.github.clientelitle.glowplayer.ui.utils.reachUnderStatusBar
import kotlinx.coroutines.glowplayer.collectLatest
import kotlinx.coroutines.launch

private const val MILLIS_PER_SECOND = 1000L

// Below this a preview has shown too little to be worth resuming from; the video opens as any other.
private const val MIN_HANDOFF_POSITION_MS = 1_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onVideoClick: (Video) -> Unit,
    onContinueWatchingClick: (Video) -> Unit,
    onOpenPreview: (Video, positionMs: Long) -> Unit,
    onShortClick: (ShortsQueueSource) -> Unit,
    onSearchClick: () -> Unit,
    showSearchAction: Boolean = true,
    onNavigateToHistory: () -> Unit = {},
    onOpenShortsFeed: () -> Unit = {},
    onPlayMix: (videos: List<Video>, title: String) -> Unit = { _, _ -> },
    onOpenDownloads: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val preferences = remember(context) { PlayerPreferences(context) }
    val topBarHideOnScroll by preferences.topBarHideOnScroll.collectAsStateWithLifecycle(initialValue = true)
    val homeViewMode by preferences.homeViewMode.collectAsStateWithLifecycle(initialValue = HomeViewMode.GRID)
    val homeFeedColumns by preferences.homeFeedColumns.collectAsStateWithLifecycle(initialValue = HomeFeedColumns.AUTO)
    val homeFeedEnabled by preferences.homeFeedEnabled.collectAsStateWithLifecycle(initialValue = true)
    val refreshHomeOnReselect by preferences.refreshHomeOnReselect.collectAsStateWithLifecycle(initialValue = true)
    val showAppLogoIcon by preferences.showAppLogoIcon.collectAsStateWithLifecycle(initialValue = true)
    val deepGlowPlayerActive by preferences.deepGlowPlayerActive.collectAsStateWithLifecycle(initialValue = false)

    val gridStates = rememberHomeGridStates()
    val coroutineScope = rememberCoroutineScope()
    val chips by viewModel.chips.collectAsStateWithLifecycle()
    val headerState = rememberGlowPlayerScrollAwayState()
    val headerSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val snackbarHostState = remember { SnackbarHostState() }
    val refreshFailed = stringResource(R.string.home_refresh_failed)
    val retryLabel = stringResource(R.string.retry)

    LaunchedEffect(viewModel) {
        viewModel.refreshFailures.collectLatest {
            val result = snackbarHostState.showSnackbar(refreshFailed, actionLabel = retryLabel, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) viewModel.refreshFeed()
        }
    }
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.accountFeedFallbacks.collectLatest { message ->
            snackbarHostState.showSnackbar(resources.getString(message), duration = SnackbarDuration.Short)
        }
    }

    HomeFeedEffects(
        viewModel = viewModel,
        uiState = uiState,
        chips = chips,
        gridStates = gridStates,
        homeFeedEnabled = homeFeedEnabled,
        refreshHomeOnReselect = refreshHomeOnReselect,
    )

    val previewViewModel: HomePreviewViewModel = hiltViewModel()
    HomePreviewEffects(
        viewModel = previewViewModel,
        gridState = gridStates.feed,
        videos = uiState.videos,
        enabled = homeFeedEnabled && chips.isAll && homeViewMode != HomeViewMode.LIST,
    )
    val openVideo: (Video) -> Unit = { video ->
        viewModel.noteOpened(video.id)
        val previewedTo = previewViewModel.openAt(video.id)
        if (previewedTo != null && previewedTo >= MIN_HANDOFF_POSITION_MS) onOpenPreview(video, previewedTo) else onVideoClick(video)
    }
    val previewOverlay =
        rememberHomePreviewOverlay(previewViewModel) { videoId ->
            uiState.videos.firstOrNull { it.id == videoId }?.let(openVideo)
        }

    val haptic = LocalHapticFeedback.current
    val homeLabel = stringResource(R.string.nav_home)
    val deepGlowPlayerLabel = stringResource(R.string.deep_glowplayer_mode_title)
    val reselectHome: () -> Unit = { TabScrollEventBus.emitScrollToTop(GlowPlayerTab.Home.route) }
    val toggleDeepGlowPlayer: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        coroutineScope.launch { DeepGlowPlayerManager.toggle(context) }
    }
    val logoClicks = Modifier.homeLogoClicks(homeLabel, deepGlowPlayerLabel, onClick = reselectHome, onLongClick = toggleDeepGlowPlayer)
    OnTabReselected(GlowPlayerTab.Home.route) { headerState.show(headerSpec) }

    Scaffold(
        modifier = modifier.fillMaxSize().reachUnderStatusBar(),
        contentWindowInsets = WindowInsets(0.dp),
        snackbarHost = {
            SnackbarHost(snackbarHostState, Modifier.floatAboveBottomChrome(LocalGlowPlayerBottomInsets.current))
        },
    ) { padding ->
        GlowPlayerScrollAwayLayout(
            modifier = Modifier.padding(padding),
            state = headerState,
            hideOnScroll = topBarHideOnScroll,
            header = {
                GlowPlayerTopBar(
                    title = {
                        Text(
                            stringResource(R.string.app_name_uppercase),
                            modifier = logoClicks,
                            style =
                                MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp,
                                ),
                        )
                    },
                    leading =
                        if (showAppLogoIcon) {
                            {
                                GlowPlayerHeaderLogoIcon(
                                    isDeepGlowPlayerActive = deepGlowPlayerActive,
                                    modifier = Modifier.size(32.dp).then(logoClicks),
                                )
                            }
                        } else {
                            null
                        },
                    actions = {
                        if (showSearchAction) {
                            IconButton(onClick = onSearchClick) {
                                Icon(
                                    Icons.Outlined.Search,
                                    contentDescription = stringResource(R.string.search),
                                )
                            }
                        }
                    },
                )
                if (homeFeedEnabled && chips.chips.size > 1) {
                    HomeChipRow(
                        state = chips,
                        onSelect = { key ->
                            coroutineScope.launch { headerState.show(headerSpec) }
                            viewModel.selectChip(key)
                        },
                    )
                }
            },
        ) { topPadding ->
            ResettableHomePullToRefreshBox(
                resetKey = uiState.isLoading && uiState.videos.isEmpty(),
                isRefreshing = if (chips.isAll) uiState.isRefreshing else chips.isRefreshing,
                onRefresh = { if (chips.isAll) viewModel.refreshFeed() else viewModel.refreshSelectedChip() },
                indicatorTopPadding = topPadding,
                modifier = Modifier.fillMaxSize(),
            ) {
                CompositionLocalProvider(LocalVideoCardThumbnailOverlay provides previewOverlay) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        HomeFeedBody(
                            viewModel = viewModel,
                            uiState = uiState,
                            chips = chips,
                            gridStates = gridStates,
                            feedLayout = rememberFeedGridLayout(maxWidth, homeFeedColumns),
                            isListView = homeViewMode == HomeViewMode.LIST,
                            homeFeedEnabled = homeFeedEnabled,
                            onVideoClick = openVideo,
                            onContinueWatchingClick = { video ->
                                viewModel.noteOpened(video.id)
                                onContinueWatchingClick(video)
                            },
                            onPlayMix = onPlayMix,
                            onShortClick = onShortClick,
                            onNavigateToHistory = onNavigateToHistory,
                            onOpenShortsFeed = onOpenShortsFeed,
                            onOpenDownloads = onOpenDownloads,
                            topPadding = topPadding,
                            headerOffsetPx = { headerState.headerOffsetPx },
                        )
                    }
                }
            }
        }
    }
}

// Deliberately not data/model's VideoHistoryEntry.toVideo(): that one carries isShort, which would
// reroute a resumed short to the Shorts player instead of the video player.
internal fun VideoHistoryEntry.toResumeVideo(): Video =
    Video(
        id = videoId,
        title = title,
        channelName = channelName,
        channelId = channelId,
        thumbnailUrl = thumbnailUrl,
        duration = (duration / MILLIS_PER_SECOND).toInt(),
        viewCount = 0L,
        uploadDate = "",
        timestamp = 0L,
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResettableHomePullToRefreshBox(
    resetKey: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    indicatorTopPadding: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    key(resetKey) {
        GlowPlayerPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            indicatorTopPadding = indicatorTopPadding,
            modifier = modifier,
            content = content,
        )
    }
}
