package org.example.app.compose.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.composeunstyled.Text
import com.composeunstyled.UnstyledButton
import org.example.app.compose.components.AppButton
import org.example.app.compose.components.EmptyState
import org.example.app.compose.components.ScreenHeader
import org.example.app.compose.theme.AppColors
import org.example.app.compose.theme.AppPreview
import org.example.app.compose.theme.AppText
import org.example.app.compose.theme.color
import org.example.app.compose.theme.textStyle
import org.example.app.presentation.notes.NoteSummary
import org.example.app.presentation.notes.NotesUiState
import org.example.app.presentation.notes.SyncIndicator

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
        SyncStatusLine(state.sync, Modifier.padding(horizontal = 16.dp))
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
            note.syncLabel?.let { label ->
                Text(label, style = textStyle(AppText.Caption), color = color(AppColors.Warning))
            }
        }
    }
}

@Composable
private fun SyncStatusLine(sync: SyncIndicator, modifier: Modifier = Modifier) {
    val dotColor = when (sync.state) {
        Synced -> color(AppColors.Positive)
        Waiting -> color(AppColors.Warning)
        Offline -> color(AppColors.ContentMuted)
    }
    // A polite live region, so screen readers announce each change.
    Row(
        modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).background(dotColor, CircleShape))
        Text(sync.label, style = textStyle(AppText.Caption), color = color(AppColors.ContentMuted))
    }
}

@Preview
@Composable
private fun NotesScreenPreview() = AppPreview {
    NotesScreen(
        state = NotesUiState(
            appName = "Notes",
            notes = [
                NoteSummary(id = "1", title = "Groceries", preview = "Milk, eggs, bread", syncLabel = null),
                NoteSummary(id = "2", title = "Untitled", preview = "", syncLabel = null),
            ],
            sync = SyncIndicator("Synced", Synced),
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
            notes = [NoteSummary(id = "1", title = "Groceries", preview = "Milk, eggs, bread", syncLabel = null)],
            sync = SyncIndicator("Synced", Synced),
            noteLimitMessage = "You have 1000 notes, the most allowed. Delete one to add another.",
        ),
        onNoteClick = {},
        onCreateNote = {},
    )
}

@Preview
@Composable
private fun NotesScreenOfflinePreview() = AppPreview {
    NotesScreen(
        state = NotesUiState(
            appName = "Notes",
            notes = [
                NoteSummary(id = "1", title = "Groceries", preview = "Milk, eggs, bread", syncLabel = "Not synced"),
                NoteSummary(id = "2", title = "Ideas", preview = "A notes app", syncLabel = null),
            ],
            sync = SyncIndicator("Offline · 1 note not synced", Offline),
        ),
        onNoteClick = {},
        onCreateNote = {},
    )
}

@Preview
@Composable
private fun NotesScreenEmptyPreview() = AppPreview {
    NotesScreen(
        state = NotesUiState(appName = "Notes", notes = [], sync = SyncIndicator("Connecting…", Waiting)),
        onNoteClick = {},
        onCreateNote = {},
    )
}
