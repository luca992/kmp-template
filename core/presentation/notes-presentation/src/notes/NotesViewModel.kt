package org.example.app.presentation.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.example.app.domain.config.AppConfig
import org.example.app.domain.note.Note
import org.example.app.domain.note.NoteLimits
import org.example.app.domain.note.NoteRepository
import org.example.app.domain.note.NoteSync
import org.example.app.domain.note.ServerConnection
import org.example.app.domain.note.usecase.CreateNoteUseCase

data class NotesUiState(
    val appName: String,
    val notes: List<NoteSummary>,
    val sync: SyncIndicator,
    /** Shown in place of creating a note once the device holds the most notes allowed. */
    val noteLimitMessage: String? = null,
)

data class NoteSummary(
    val id: String,
    val title: String,
    val preview: String,
    /** Says the server lacks a change to this note; null once it has them all. */
    val syncLabel: String?,
) {
    companion {
        /** The title of a note whose own title is blank. */
        internal const val UNTITLED = "Untitled"
        internal const val NOT_SYNCED = "Not synced"
    }
}

/** Whether the server is reachable and the notes are in step with it, as the notes list shows it. */
data class SyncIndicator(val label: String, val state: State) {
    enum class State { Synced, Waiting, Offline }
}

@ContributesIntoMap(AppScope::class)
@ViewModelKey
@Inject
class NotesViewModel(
    repository: NoteRepository,
    sync: NoteSync,
    private val createNoteUseCase: CreateNoteUseCase,
    config: AppConfig,
) : ViewModel() {
    val state: StateFlow<NotesUiState> = combine(repository.notes, sync.connection) { notes, connection ->
        val sync = syncIndicator(connection, unsyncedNotes = notes.count { !it.synced })
        NotesUiState(config.appName, notes.map(Note::toSummary), sync, noteLimitMessage(notes.size))
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        NotesUiState(config.appName, [], syncIndicator(Connecting, unsyncedNotes = 0)),
    )

    fun createNote(onCreated: (noteId: String) -> Unit) {
        viewModelScope.launch {
            when (val result = createNoteUseCase()) {
                is Created -> onCreated(result.note.id)
                // The state already explains the limit.
                TooManyNotes -> Unit
            }
        }
    }
}

private fun noteLimitMessage(noteCount: Int) = if (noteCount < NoteLimits.MAX_NOTES) {
    null
} else {
    "You have ${NoteLimits.MAX_NOTES} notes, the most allowed. Delete one to add another."
}

private fun syncIndicator(connection: ServerConnection, unsyncedNotes: Int): SyncIndicator {
    val notSynced = when (unsyncedNotes) {
        0 -> null
        1 -> "1 note not synced"
        else -> "$unsyncedNotes notes not synced"
    }
    return when (connection) {
        Online if notSynced == null -> SyncIndicator("Synced", Synced)
        Online -> SyncIndicator("Online · $notSynced", Waiting)
        Connecting -> SyncIndicator(listOfNotNull("Connecting…", notSynced).joinToString(" · "), Waiting)
        Offline -> SyncIndicator(listOfNotNull("Offline", notSynced).joinToString(" · "), Offline)
    }
}

private fun Note.toSummary() = NoteSummary(
    id = id,
    title = title.ifBlank { NoteSummary.UNTITLED },
    preview = body.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty(),
    syncLabel = if (synced) null else NoteSummary.NOT_SYNCED,
)
