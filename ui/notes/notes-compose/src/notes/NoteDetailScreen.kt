package org.example.app.compose.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop
import org.example.app.compose.components.AppButton
import org.example.app.compose.components.AppTextField
import org.example.app.compose.components.EmptyState
import org.example.app.compose.components.ScreenHeader
import org.example.app.compose.theme.AppPreview
import org.example.app.compose.theme.AppText
import org.example.app.compose.theme.textStyle
import org.example.app.domain.note.NoteLimits
import org.example.app.presentation.notes.NoteDetailUiState

@Composable
fun NoteDetailScreen(
    state: NoteDetailUiState,
    onEdit: (title: String, body: String) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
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
}

/** Edits local text state seeded once from [initial]; later state updates are this editor's own saves. */
@Composable
private fun NoteEditor(initial: NoteDetailUiState.Editing, onEdit: (title: String, body: String) -> Unit) {
    val title = rememberTextFieldState(initial.title)
    val body = rememberTextFieldState(initial.body)
    val currentOnEdit by rememberUpdatedState(onEdit)
    LaunchedEffect(title, body) {
        snapshotFlow { title.text.toString() to body.text.toString() }
            .drop(1)
            .collect { [editedTitle, editedBody] -> currentOnEdit(editedTitle, editedBody) }
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppTextField(
            state = title,
            placeholder = "Title",
            style = textStyle(AppText.ScreenTitle),
            singleLine = true,
            maxLength = NoteLimits.MAX_TITLE_LENGTH,
            modifier = Modifier.fillMaxWidth(),
        )
        AppTextField(
            state = body,
            placeholder = "Start writing",
            style = textStyle(AppText.Body),
            maxLength = NoteLimits.MAX_BODY_LENGTH,
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
    }
}

@Preview
@Composable
private fun NoteDetailScreenPreview() = AppPreview {
    NoteDetailScreen(
        state = NoteDetailUiState.Editing(title = "Groceries", body = "Milk\nEggs\nBread"),
        onEdit = { _, _ -> },
        onDelete = {},
        onBack = {},
    )
}

@Preview
@Composable
private fun NoteDetailScreenLoadingPreview() = AppPreview {
    NoteDetailScreen(state = Loading, onEdit = { _, _ -> }, onDelete = {}, onBack = {})
}

@Preview
@Composable
private fun NoteDetailScreenMissingPreview() = AppPreview {
    NoteDetailScreen(state = Missing, onEdit = { _, _ -> }, onDelete = {}, onBack = {})
}
