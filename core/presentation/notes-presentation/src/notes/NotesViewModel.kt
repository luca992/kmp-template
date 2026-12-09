package org.example.app.presentation.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.example.app.domain.config.AppConfig
import org.example.app.domain.note.Note
import org.example.app.domain.note.NoteLimits
import org.example.app.domain.note.NoteRepository
import org.example.app.domain.note.usecase.CreateNoteUseCase

data class NotesUiState(
    val appName: String,
    val notes: List<NoteSummary>,
    /** Shown in place of creating a note once the device holds the most notes allowed. */
    val noteLimitMessage: String? = null,
)

data class NoteSummary(
    val id: String,
    val title: String,
    val preview: String,
) {
    companion {
        /** The title of a note whose own title is blank. */
        internal const val UNTITLED = "Untitled"
    }
}

@ContributesIntoMap(AppScope::class)
@ViewModelKey
@Inject
class NotesViewModel(
    repository: NoteRepository,
    private val createNoteUseCase: CreateNoteUseCase,
    config: AppConfig,
) : ViewModel() {
    val state: StateFlow<NotesUiState> = repository.notes
        .map { notes -> NotesUiState(config.appName, notes.map(Note::toSummary), noteLimitMessage(notes.size)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState(config.appName, []))

    fun createNote(onCreated: (noteId: String) -> Unit) {
        viewModelScope.launch { createNoteUseCase()?.let { onCreated(it.id) } }
    }
}

private fun noteLimitMessage(noteCount: Int) = if (noteCount < NoteLimits.MAX_NOTES) {
    null
} else {
    "You have ${NoteLimits.MAX_NOTES} notes, the most allowed. Delete one to add another."
}

private fun Note.toSummary() = NoteSummary(
    id = id,
    title = title.ifBlank { NoteSummary.UNTITLED },
    preview = body.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty(),
)
