package io.github.clientelitle.glowplayer.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.local.ViewHistory
import io.github.clientelitle.glowplayer.data.localmedia.LocalLibrary
import io.github.clientelitle.glowplayer.data.localmedia.LocalMediaItem
import io.github.clientelitle.glowplayer.data.localmedia.LocalMediaPreferences
import io.github.clientelitle.glowplayer.data.localmedia.LocalMediaRepository
import io.github.clientelitle.glowplayer.data.localmedia.LocalMediaSettings
import io.github.clientelitle.glowplayer.data.localmedia.hiddenReason
import io.github.clientelitle.glowplayer.ui.components.shared.MediaKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.first
import kotlinx.coroutines.glowplayer.flowOn
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.glowplayer.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject

private const val SHARING_TIMEOUT_MS = 5_000L

// Minute precision is all the watch states need, and it lets an unchanged rebuild compare equal so
// stateIn drops it instead of recomposing the grid.
private fun stateClockMs(): Long = Instant.now().truncatedTo(ChronoUnit.MINUTES).toEpochMilli()

/** Whether a tab lists every file or groups them: folders on both tabs, albums and artists on Music. */
enum class LocalView {
    ALL,
    FOLDERS,
    ALBUMS,
    ARTISTS,
    ;

    val musicOnly: Boolean get() = this == ALBUMS || this == ARTISTS
}

/** What the viewer has chosen to look at, as opposed to what the device holds. */
data class LocalMediaSelection(
    val kind: MediaKind = MediaKind.Videos,
    val view: LocalView = LocalView.ALL,
    val openFolderId: String? = null,
    val filters: LocalFilters = LocalFilters(),
)

data class LocalMediaUiState(
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    val selection: LocalMediaSelection = LocalMediaSelection(),
    val settings: LocalMediaSettings = LocalMediaSettings(),
    /** The files the current tab shows after search, filters and sort, or the open folder's. */
    val items: List<LocalMediaItem> = emptyList(),
    val totalCount: Int = 0,
    val folders: List<LocalFolder> = emptyList(),
    val openFolder: LocalFolder? = null,
    /** Folder rows instead of files: the Folders view with no folder open and nothing searched. */
    val listsFolders: Boolean = false,
    val continueWatching: List<LocalMediaItem> = emptyList(),
    val hiddenCount: Int = 0,
    /** Videos and music are both on, so the screen offers the switch between them. */
    val bothKinds: Boolean = true,
    val playback: LocalPlayback = LocalPlayback(),
    val nowMs: Long = 0L,
)

@HiltViewModel
class LocalMediaViewModel
    @Inject
    constructor(
        private val repository: LocalMediaRepository,
        private val preferences: LocalMediaPreferences,
        viewHistory: ViewHistory,
    ) : ViewModel() {
        private val selection = MutableStateGlowPlayer(LocalMediaSelection())

        private val playback =
            viewHistory
                .getLocalHistoryGlowPlayer()
                .map { entries ->
                    LocalPlayback(
                        fraction = entries.filter { it.duration > 0 }.associate { it.videoId to (it.position.toFloat() / it.duration) },
                        lastPlayedMs = entries.associate { it.videoId to it.timestamp },
                    )
                }.distinctUntilChanged()

        val uiState: StateGlowPlayer<LocalMediaUiState> =
            combine(repository.library, preferences.settings, playback, selection) { library, settings, played, chosen ->
                buildState(library, settings, played, chosen, stateClockMs())
            }.flowOn(Dispatchers.Default)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SHARING_TIMEOUT_MS), LocalMediaUiState())

        val isRefreshing: StateGlowPlayer<Boolean> = repository.refreshing

        init {
            viewModelScope.launch {
                val saved = preferences.savedFilters.first()
                selection.update { it.copy(filters = it.filters.restoring(saved)) }
            }
        }

        fun refresh() = repository.refresh()

        fun selectKind(kind: MediaKind) =
            selection.update {
                val view = if (kind == MediaKind.Videos && it.view.musicOnly) LocalView.ALL else it.view
                it.copy(kind = kind, view = view, openFolderId = null)
            }

        fun selectView(view: LocalView) = selection.update { it.copy(view = view, openFolderId = null) }

        fun openFolder(folderId: String?) = selection.update { it.copy(openFolderId = folderId) }

        fun updateFilters(change: (LocalFilters) -> LocalFilters) {
            val before = selection.value.filters
            selection.update { it.copy(filters = change(it.filters)) }
            val after = selection.value.filters
            if (after.toSaved() != before.toSaved()) viewModelScope.launch { preferences.saveFilters(after.toSaved()) }
        }

        fun hideFolder(
            folderId: String,
            folderName: String,
        ) {
            viewModelScope.launch { preferences.setFolderHidden(folderId, hidden = true, folderName = folderName) }
            selection.update { if (it.openFolderId == folderId) it.copy(openFolderId = null) else it }
        }

        fun hideFiles(items: List<LocalMediaItem>) {
            viewModelScope.launch { preferences.setFilesHidden(items.map { it.mediaId }, hidden = true) }
        }

        fun setFavourite(
            items: List<LocalMediaItem>,
            favourite: Boolean,
        ) {
            viewModelScope.launch { preferences.setFavourite(items.map { it.mediaId }, favourite) }
        }

        fun removeFromContinueWatching(item: LocalMediaItem) {
            viewModelScope.launch { preferences.dismissFromContinueWatching(item.mediaId, System.currentTimeMillis()) }
        }

        fun setVideosAsGrid(grid: Boolean) {
            viewModelScope.launch { preferences.setVideosAsGrid(grid) }
        }
    }

/** Everything the screen shows, from what the device holds and what the viewer chose. Pure, for tests. */
internal fun buildState(
    library: LocalLibrary,
    settings: LocalMediaSettings,
    playback: LocalPlayback,
    selection: LocalMediaSelection,
    nowMs: Long,
): LocalMediaUiState {
    val kind = shownKind(selection.kind, settings)
    val chosen = if (kind == selection.kind) selection else selection.copy(kind = kind, view = LocalView.ALL, openFolderId = null)
    val all = if (kind == MediaKind.Videos) library.videos else library.music
    val (hidden, shown) = all.partition { it.hiddenReason(settings) != null }
    val folders =
        when (chosen.view) {
            LocalView.ALBUMS -> shown.albums()
            LocalView.ARTISTS -> shown.artists()
            else -> shown.folders()
        }
    val openFolder = chosen.openFolderId?.let { id -> folders.firstOrNull { it.id == id } }
    val source = openFolder?.items ?: shown
    return LocalMediaUiState(
        isLoading = false,
        failed = library.failed,
        selection = chosen,
        settings = settings,
        items =
            source.applyLocalFilters(
                chosen.filters,
                playback,
                nowMs,
                keepOrder = isAlbumGroup(openFolder?.id),
                favouriteIds = settings.favouriteIds,
            ),
        totalCount = shown.size,
        folders = folders,
        openFolder = openFolder,
        listsFolders = chosen.view != LocalView.ALL && openFolder == null && chosen.filters.query.isBlank(),
        continueWatching =
            if (kind == MediaKind.Videos && settings.showContinueWatching) {
                shown.continueWatching(playback, nowMs, settings.continueDismissedAtMs)
            } else {
                emptyList()
            },
        hiddenCount = hidden.size,
        bothKinds = settings.readsVideos && settings.readsMusic,
        playback = playback,
        nowMs = nowMs,
    )
}

/** The kind the screen shows: the one chosen, unless that kind is switched off in settings. */
internal fun shownKind(
    chosen: MediaKind,
    settings: LocalMediaSettings,
): MediaKind =
    when {
        chosen == MediaKind.Videos && !settings.readsVideos -> MediaKind.Music
        chosen == MediaKind.Music && !settings.readsMusic -> MediaKind.Videos
        else -> chosen
    }
