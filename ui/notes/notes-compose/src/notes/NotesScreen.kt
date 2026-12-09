package org.example.app.compose.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.composeunstyled.Text
import com.composeunstyled.UnstyledButton
import org.example.app.presentation.notes.NoteSummary
import org.example.app.presentation.notes.NotesUiState
import org.example.app.compose.components.AppButton
import org.example.app.compose.components.EmptyState
import org.example.app.compose.components.ScreenHeader
import org.example.app.compose.theme.AppColors
import org.example.app.compose.theme.AppPreview
import org.example.app.compose.theme.AppText
import org.example.app.compose.theme.color
import org.example.app.compose.theme.textStyle

@Composable
fun NotesScreen(
    state: NotesUiState,
    onNoteClick: (noteId: String) -> Unit,
    onCreateNote: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = state.appName,
            actions = { if (state.noteLimitMessage == null) AppButton(text = "New", onClick = onCreateNote) },
        )
        state.noteLimitMessage?.let { message ->
            Text(
                message,
                style = textStyle(AppText.Caption),
                color = color(AppColors.ContentMuted),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        if (state.notes.isEmpty()) {
            EmptyState("No notes yet")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.notes, key = NoteSummary::id) { note ->
                    NoteRow(note, onClick = { onNoteClick(note.id) })
                }
            }
        }
    }
}

@Composable
private fun NoteRow(note: NoteSummary, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    UnstyledButton(
        onClick = onClick,
        contentPadding = PaddingValues(16.dp),
        contentAlignment = TopStart,
        modifier = Modifier.fillMaxWidth().clip(shape).background(color(AppColors.Surface), shape),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(note.title, style = textStyle(AppText.RowTitle), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (note.preview.isNotEmpty()) {
                Text(
                    note.preview,
                    style = textStyle(AppText.Caption),
                    color = color(AppColors.ContentMuted),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Preview
@Composable
private fun NotesScreenPreview() = AppPreview {
    NotesScreen(
        state = NotesUiState(
            appName = "Notes",
            notes = [
                NoteSummary(id = "1", title = "Groceries", preview = "Milk, eggs, bread"),
                NoteSummary(id = "2", title = "Untitled", preview = ""),
            ],
        ),
        onNoteClick = {},
        onCreateNote = {},
    )
}

@Preview
@Composable
private fun NotesScreenAtLimitPreview() = AppPreview {
    NotesScreen(
        state = NotesUiState(
            appName = "Notes",
            notes = [NoteSummary(id = "1", title = "Groceries", preview = "Milk, eggs, bread")],
            noteLimitMessage = "You have 1000 notes, the most allowed. Delete one to add another.",
        ),
        onNoteClick = {},
        onCreateNote = {},
    )
}

@Preview
@Composable
private fun NotesScreenEmptyPreview() = AppPreview {
    NotesScreen(state = NotesUiState(appName = "Notes", notes = []), onNoteClick = {}, onCreateNote = {})
}
