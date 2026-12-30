package io.github.clientelitle.glowplayer.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.data.model.Video
import io.github.clientelitle.glowplayer.data.music.DownloadedTrack
import io.github.clientelitle.glowplayer.data.music.model.MusicTrack
import io.github.clientelitle.glowplayer.data.stats.RecapPeriod
import io.github.clientelitle.glowplayer.data.video.DownloadedVideo
import io.github.clientelitle.glowplayer.ui.OnTabReselected
import io.github.clientelitle.glowplayer.ui.components.layout.flowBottomContentPadding
import io.github.clientelitle.glowplayer.ui.components.layout.navigation.GlowPlayerTab
import io.github.clientelitle.glowplayer.ui.components.layout.topbar.GlowPlayerTopBar
import io.github.clientelitle.glowplayer.ui.components.library.LibraryNavigationRow
import io.github.clientelitle.glowplayer.ui.components.library.LibrarySection
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerEmptyState
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerMaxContentWidth
import io.github.clientelitle.glowplayer.ui.components.shared.MediaKind
import io.github.clientelitle.glowplayer.ui.components.stats.RecapEntryCard
import java.time.format.TextStyle

private val ListVerticalPadding = 12.dp
private val ShelfSpacing = 24.dp
private val RecapCardPadding = 16.dp

@Composable
fun LibraryScreen(
    onNavigateToHistory: () -> Unit,
    onNavigateToPlaylists: (MediaKind?) -> Unit,
    onNavigateToLikedVideos: () -> Unit,
    onNavigateToLikedMusic: () -> Unit,
    onNavigateToWatchLater: () -> Unit,
    onNavigateToSavedShorts: () -> Unit,
    onNavigateToDownloads: () -> Unit,
    onNavigateToLocalMedia: () -> Unit,
    onNavigateToNotes: () -> Unit,
    onNavigateToSavedComments: () -> Unit,
    onManageData: () -> Unit,
    onOpenRecap: (RecapPeriod?) -> Unit,
    onVideoClick: (Video) -> Unit,
    onHistoryVideoClick: (Video) -> Unit,
    onMusicClick: (MusicTrack, List<MusicTrack>, String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onMusicPlaylistClick: (String) -> Unit,
    onDownloadedVideoClick: (List<DownloadedVideo>, Int) -> Unit,
    onDownloadedMusicClick: (List<DownloadedTrack>, Int) -> Unit,
    onSavedShortClick: (Video) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val shortsEnabled by viewModel.shortsEnabled.collectAsStateWithLifecycle()
    val shelfPreviewsEnabled by viewModel.shelfPreviewsEnabled.collectAsStateWithLifecycle()
    val separatePlaylistKinds by viewModel.separatePlaylistKinds.collectAsStateWithLifecycle()
    val isLibraryEmpty by viewModel.isLibraryEmpty.collectAsStateWithLifecycle()
    val recapReady by viewModel.recapReady.collectAsStateWithLifecycle()
    val notesCount by viewModel.notesCount.collectAsStateWithLifecycle()
    val savedCommentsCount by viewModel.savedCommentsCount.collectAsStateWithLifecycle()
    val hiddenSections by viewModel.hiddenSections.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val listState = rememberLazyListState()
    OnTabReselected(GlowPlayerTab.Library.route) { listState.animateScrollToItem(0) }
    val openSection: (LibrarySection) -> Unit = { section ->
        when (section) {
            LibrarySection.HISTORY -> onNavigateToHistory()
            LibrarySection.PLAYLISTS -> onNavigateToPlaylists(null)
            LibrarySection.VIDEO_PLAYLISTS -> onNavigateToPlaylists(MediaKind.Videos)
            LibrarySection.MUSIC_PLAYLISTS -> onNavigateToPlaylists(MediaKind.Music)
            LibrarySection.WATCH_LATER -> onNavigateToWatchLater()
            LibrarySection.LIKED_VIDEOS -> onNavigateToLikedVideos()
            LibrarySection.LIKED_MUSIC -> onNavigateToLikedMusic()
            LibrarySection.DOWNLOADS -> onNavigateToDownloads()
            LibrarySection.SAVED_SHORTS -> onNavigateToSavedShorts()
            LibrarySection.LOCAL_MEDIA -> onNavigateToLocalMedia()
            LibrarySection.NOTES -> onNavigateToNotes()
            LibrarySection.SAVED_COMMENTS -> onNavigateToSavedComments()
            LibrarySection.SETTINGS -> onManageData()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = { GlowPlayerTopBar(title = stringResource(R.string.library)) },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier =
                modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(top = ListVerticalPadding, bottom = flowBottomContentPadding(ListVerticalPadding)),
            verticalArrangement = Arrangement.spacedBy(ShelfSpacing),
        ) {
            item(key = "recap", contentType = "recap") {
                RecapEntryCard(
                    readyLabel =
                        when (val ready = recapReady) {
                            is RecapPeriod.Month -> "${ready.month.month.getDisplayName(
                                TextStyle.FULL_STANDALONE,
                                locale,
                            )} ${ready.month.year}"

                            is RecapPeriod.Year -> ready.year.toString()

                            else -> null
                        },
                    onOpen = {
                        val period = recapReady
                        viewModel.onRecapHandled()
                        onOpenRecap(period)
                    },
                    onDismiss = viewModel::onRecapHandled,
                    modifier = Modifier.padding(horizontal = RecapCardPadding),
                )
            }
            val hidden = hiddenSections ?: return@LazyColumn
            val contentSections = visibleContentSections(hidden, separatePlaylistKinds, shortsEnabled)
            val settingsSections = visibleSettingsSections(hidden, notesEnabled = notesCount != null)
            if (shelfPreviewsEnabled && isLibraryEmpty) {
                item(key = "library-empty", contentType = "empty") {
                    GlowPlayerEmptyState(
                        title = stringResource(R.string.library_empty_title),
                        subtitle = stringResource(R.string.library_empty_body),
                        icon = Icons.Outlined.VideoLibrary,
                    )
                }
            } else if (shelfPreviewsEnabled) {
                libraryShelves(
                    viewModel = viewModel,
                    sections = contentSections,
                    onOpenSection = openSection,
                    onVideoClick = onVideoClick,
                    onHistoryVideoClick = onHistoryVideoClick,
                    onMusicClick = onMusicClick,
                    onPlaylistClick = onPlaylistClick,
                    onMusicPlaylistClick = onMusicPlaylistClick,
                    onDownloadedVideoClick = onDownloadedVideoClick,
                    onDownloadedMusicClick = onDownloadedMusicClick,
                    onSavedShortClick = onSavedShortClick,
                )
            } else if (contentSections.isNotEmpty()) {
                item(key = "sections", contentType = "navigation-section") {
                    val counts by viewModel.counts.collectAsStateWithLifecycle()
                    LibrarySectionList(sections = contentSections, counts = counts, onOpenSection = openSection)
                }
            }

            // An empty library has no shelves, but downloads from an earlier install can still be found.
            val emptyLibraryDownloads = shelfPreviewsEnabled && isLibraryEmpty && LibrarySection.DOWNLOADS in contentSections
            if (emptyLibraryDownloads || settingsSections.isNotEmpty()) {
                item(key = "settings-data", contentType = "navigation-section") {
                    Column(modifier = Modifier.widthIn(max = GlowPlayerMaxContentWidth).padding(horizontal = 16.dp)) {
                        LibrarySectionHeader(stringResource(R.string.library_settings_data_header))
                        if (emptyLibraryDownloads) {
                            LibraryNavigationRow(
                                icon = LibrarySection.DOWNLOADS.icon,
                                title = LibrarySection.DOWNLOADS.title,
                                subtitle = stringResource(R.string.empty_downloads),
                                onClick = onNavigateToDownloads,
                            )
                        }
                        settingsSections.forEach { section ->
                            val (countRes, count) =
                                when (section) {
                                    LibrarySection.NOTES -> R.plurals.notes_count to (notesCount ?: 0)
                                    LibrarySection.SAVED_COMMENTS -> R.plurals.saved_comments_count to savedCommentsCount
                                    else -> 0 to 0
                                }
                            if (count > 0) {
                                LibraryNavigationRow(
                                    icon = section.icon,
                                    title = section.title,
                                    subtitle = pluralStringResource(countRes, count, count),
                                    onClick = { openSection(section) },
                                )
                            } else {
                                LibrarySectionRow(section = section, counts = null, onClick = { openSection(section) })
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

internal fun LazyListScope.libraryShelves(
    viewModel: LibraryViewModel,
    sections: List<LibrarySection>,
    onOpenSection: (LibrarySection) -> Unit,
    onVideoClick: (Video) -> Unit,
    onHistoryVideoClick: (Video) -> Unit,
    onMusicClick: (MusicTrack, List<MusicTrack>, String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onMusicPlaylistClick: (String) -> Unit,
    onDownloadedVideoClick: (List<DownloadedVideo>, Int) -> Unit,
    onDownloadedMusicClick: (List<DownloadedTrack>, Int) -> Unit,
    onSavedShortClick: (Video) -> Unit,
) {
    sections.forEach { section ->
        val onTitleClick = { onOpenSection(section) }
        when (section) {
            LibrarySection.HISTORY, LibrarySection.LIKED_MUSIC -> {
                item(key = section.name, contentType = "media-shelf") {
                    LibraryMediaShelfRoute(
                        section = section,
                        itemsGlowPlayer = if (section == LibrarySection.HISTORY) viewModel.history else viewModel.likedMusic,
                        onTitleClick = onTitleClick,
                        onVideoClick = if (section == LibrarySection.HISTORY) onHistoryVideoClick else onVideoClick,
                        onMusicClick = onMusicClick,
                        onDownloadedVideoClick = onDownloadedVideoClick,
                        onDownloadedMusicClick = onDownloadedMusicClick,
                    )
                }
            }

            LibrarySection.PLAYLISTS, LibrarySection.VIDEO_PLAYLISTS, LibrarySection.MUSIC_PLAYLISTS -> {
                item(key = section.name, contentType = "playlist-shelf") {
                    LibraryPlaylistsShelf(
                        section = section,
                        videoPlaylistsGlowPlayer = viewModel.playlists.takeIf { section != LibrarySection.MUSIC_PLAYLISTS },
                        musicPlaylistsGlowPlayer = viewModel.musicPlaylists.takeIf { section != LibrarySection.VIDEO_PLAYLISTS },
                        onTitleClick = onTitleClick,
                        onVideoPlaylistClick = onPlaylistClick,
                        onMusicPlaylistClick = onMusicPlaylistClick,
                    )
                }
            }

            LibrarySection.WATCH_LATER, LibrarySection.LIKED_VIDEOS -> {
                item(key = section.name, contentType = "video-shelf") {
                    LibraryVideoShelf(
                        section = section,
                        videosGlowPlayer = if (section == LibrarySection.WATCH_LATER) viewModel.watchLater else viewModel.likedVideos,
                        onTitleClick = onTitleClick,
                        onVideoClick = onVideoClick,
                    )
                }
            }

            LibrarySection.DOWNLOADS -> {
                item(key = section.name, contentType = "media-shelf") {
                    val activeDownloads by viewModel.activeDownloadCount.collectAsStateWithLifecycle()
                    LibraryMediaShelfRoute(
                        section = section,
                        itemsGlowPlayer = viewModel.downloads,
                        onTitleClick = onTitleClick,
                        onVideoClick = onVideoClick,
                        onMusicClick = onMusicClick,
                        onDownloadedVideoClick = onDownloadedVideoClick,
                        onDownloadedMusicClick = onDownloadedMusicClick,
                        emptyMessage =
                            stringResource(
                                if ((activeDownloads ?: 0) > 0) R.string.downloads_section_in_progress else R.string.empty_downloads,
                            ),
                    )
                }
            }

            LibrarySection.SAVED_SHORTS -> {
                item(key = section.name, contentType = "shorts-shelf") {
                    LibraryShortsShelfRoute(
                        section = section,
                        shortsGlowPlayer = viewModel.savedShorts,
                        onTitleClick = onTitleClick,
                        onShortClick = onSavedShortClick,
                    )
                }
            }

            LibrarySection.LOCAL_MEDIA, LibrarySection.NOTES, LibrarySection.SAVED_COMMENTS, LibrarySection.SETTINGS -> {
                Unit
            }
        }
    }
}
