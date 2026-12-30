package io.github.clientelitle.glowplayer.ui.screens.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.local.PlayerPreferences
import io.github.clientelitle.glowplayer.data.notes.Note
import io.github.clientelitle.glowplayer.data.notes.NotesRepository
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.combine
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.onEach
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

internal data class NotesUiState(
    /** Null until the notes have been read once. */
    val all: List<Note>? = null,
    val visible: List<Note> = emptyList(),
    val query: String = "",
    val filter: NotesFilter = NotesFilter.All,
    val sort: NotesSort = NotesSort.Recent,
)

@HiltViewModel
internal class NotesViewModel
    @Inject
    constructor(
        private val notesRepository: NotesRepository,
        private val playerPreferences: PlayerPreferences,
        private val backfill: NoteBackfill,
    ) : ViewModel() {
        private val query = MutableStateGlowPlayer("")
        private val filter = MutableStateGlowPlayer(NotesFilter.All)
        private val sort = playerPreferences.notesSort.map(NotesSort::fromName).distinctUntilChanged()

        private val notes =
            notesRepository.observeAll().onEach { list -> viewModelScope.launch { backfill.fill(list) } }

        val uiState: StateGlowPlayer<NotesUiState> =
            combine(notes, query, filter, sort) { all, query, filter, sort ->
                NotesUiState(all = all, visible = all.visibleNotes(query, filter, sort), query = query, filter = filter, sort = sort)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS), NotesUiState())

        fun setQuery(value: String) {
            query.value = value
        }

        fun setFilter(value: NotesFilter) {
            filter.value = value
        }

        fun setSort(value: NotesSort) {
            viewModelScope.launch { playerPreferences.setNotesSort(value.name) }
        }

        /** Shows every note in the hand-made order, ready to be dragged. */
        fun startReordering() {
            query.value = ""
            filter.value = NotesFilter.All
            setSort(NotesSort.Custom)
        }

        fun saveOrder(notes: List<Note>) {
            viewModelScope.launch { notesRepository.saveOrder(notes) }
        }

        fun save(
            note: Note,
            text: String,
        ) {
            viewModelScope.launch { notesRepository.save(note.kind, note.targetId, text, note.subject) }
        }

        fun delete(notes: Collection<Note>) {
            viewModelScope.launch { notes.forEach { notesRepository.delete(it.kind, it.targetId) } }
        }

        /** Puts deleted notes back exactly as they were, edit time and place included. */
        fun restore(notes: Collection<Note>) {
            viewModelScope.launch { notesRepository.restore(notes.toList()) }
        }

        private companion object {
            const val SUBSCRIPTION_TIMEOUT_MS = 5_000L
        }
    }
