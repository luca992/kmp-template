package org.example.app.presentation.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.example.app.domain.note.NoteRepository
import org.example.app.domain.note.usecase.DeleteNoteUseCase
import org.example.app.domain.note.usecase.EditNoteUseCase

sealed interface NoteDetailUiState {
    data object Loading : NoteDetailUiState

    data object Missing : NoteDetailUiState

    data class Editing(val title: String, val body: String) : NoteDetailUiState
}

@AssistedInject
class NoteDetailViewModel(
    @Assisted private val noteId: String,
    repository: NoteRepository,
    private val editNote: EditNoteUseCase,
    private val deleteNote: DeleteNoteUseCase,
) : ViewModel() {
    val state: StateFlow<NoteDetailUiState> = repository.note(noteId)
        .map { note -> if (note == null) NoteDetailUiState.Missing else NoteDetailUiState.Editing(note.title, note.body) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NoteDetailUiState.Loading)

    fun edit(title: String, body: String) {
        viewModelScope.launch { editNote(noteId, title, body) }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            deleteNote(noteId)
            onDeleted()
        }
    }

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(noteId: String): NoteDetailViewModel
    }
}
