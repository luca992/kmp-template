package org.example.app.html.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import org.example.app.domain.note.NoteLimits
import org.example.app.html.components.AppButton
import org.example.app.html.components.EmptyState
import org.example.app.html.components.ScreenHeader
import org.example.app.presentation.notes.NoteDetailUiState
import org.jetbrains.compose.web.attributes.maxLength
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.TextArea
import org.jetbrains.compose.web.dom.TextInput

@Composable
fun NoteDetailScreen(
    state: NoteDetailUiState,
    onEdit: (title: String, body: String) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    ScreenHeader(
        title = "",
        onBack = onBack,
        actions = {
            if (state is Editing) {
                AppButton(text = "Delete", onClick = onDelete, emphasis = Quiet)
            }
        },
    )
    when (state) {
        Loading -> Unit
        Missing -> EmptyState("This note no longer exists")
        is Editing -> NoteEditor(initial = state, onEdit = onEdit)
    }
}

/** Edits local text seeded once from [initial]; later state updates are this editor's own saves. */
@Composable
private fun NoteEditor(initial: NoteDetailUiState.Editing, onEdit: (title: String, body: String) -> Unit) {
    var title by remember { mutableStateOf(initial.title) }
    var body by remember { mutableStateOf(initial.body) }
    Div({ classes("editor") }) {
        TextInput(title) {
            placeholder("Title")
            maxLength(NoteLimits.MAX_TITLE_LENGTH)
            onInput { event ->
                title = event.value
                onEdit(title, body)
            }
        }
        TextArea(body) {
            placeholder("Start writing")
            maxLength(NoteLimits.MAX_BODY_LENGTH)
            onInput { event ->
                body = event.value
                onEdit(title, body)
            }
        }
    }
}
