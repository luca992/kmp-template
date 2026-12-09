package org.example.app.html.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import org.example.app.html.components.AppButton
import org.example.app.html.components.EmptyState
import org.example.app.html.components.ScreenHeader
import org.example.app.presentation.notes.NoteSummary
import org.example.app.presentation.notes.NotesUiState
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

@Composable
fun NotesScreen(state: NotesUiState, onNoteClick: (noteId: String) -> Unit, onCreateNote: () -> Unit) {
    ScreenHeader(
        title = state.appName,
        actions = { if (state.noteLimitMessage == null) AppButton(text = "New", onClick = onCreateNote) },
    )
    P({
        classes("sync-status", state.sync.state.name.lowercase())
        // Screen readers announce each change of a status element.
        attr("role", "status")
    }) { Text(state.sync.label) }
    state.noteLimitMessage?.let { message -> P({ classes("notice") }) { Text(message) } }
    if (state.notes.isEmpty()) {
        EmptyState("No notes yet")
    } else {
        Ul({ classes("list") }) {
            state.notes.forEach { note ->
                key(note.id) {
                    Li { NoteRow(note, onClick = { onNoteClick(note.id) }) }
                }
            }
        }
    }
}

@Composable
private fun NoteRow(note: NoteSummary, onClick: () -> Unit) {
    Button({
        classes("row")
        onClick { onClick() }
    }) {
        Span({ classes("row-title") }) { Text(note.title) }
        if (note.preview.isNotEmpty()) {
            Span({ classes("row-preview") }) { Text(note.preview) }
        }
        note.syncLabel?.let { label -> Span({ classes("row-status") }) { Text(label) } }
    }
}
