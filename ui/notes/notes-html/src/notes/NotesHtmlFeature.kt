package org.example.app.html.notes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.example.app.html.HtmlFeature
import org.example.app.html.HtmlNavigator
import org.example.app.html.HtmlPage
import org.example.app.html.HtmlTab
import org.example.app.html.ROOT_PATH
import org.example.app.presentation.notes.NoteDetailViewModel
import org.example.app.presentation.notes.NotesViewModel

/** The notes list, at the root page, and each note's editor. */
@ContributesIntoSet(AppScope::class)
@Inject
@Suppress("unused") // Used by Metro.
class NotesHtmlFeature : HtmlFeature {
    override val tab = HtmlTab(title = "Notes", path = ROOT_PATH, order = 0)
    override val pages: List<HtmlPage> = [NotesListPage, NotePage]
}

private const val NOTE_PATH_PREFIX = "/notes/"

private fun notePath(noteId: String) = NOTE_PATH_PREFIX + noteId

private object NotesListPage : HtmlPage {
    override fun matches(path: String) = path == ROOT_PATH

    @Composable
    override fun Content(path: String, navigator: HtmlNavigator) {
        val viewModel = metroViewModel<NotesViewModel>()
        val state by viewModel.state.collectAsState()
        NotesScreen(
            state = state,
            onNoteClick = { noteId -> navigator.open(notePath(noteId)) },
            onCreateNote = { viewModel.createNote { noteId -> navigator.open(notePath(noteId)) } },
        )
    }
}

private object NotePage : HtmlPage {
    override fun matches(path: String) = path.startsWith(NOTE_PATH_PREFIX)

    @Composable
    override fun Content(path: String, navigator: HtmlNavigator) {
        val noteId = path.removePrefix(NOTE_PATH_PREFIX)
        val viewModel = assistedMetroViewModel<NoteDetailViewModel, NoteDetailViewModel.Factory> { create(noteId) }
        val state by viewModel.state.collectAsState()
        NoteDetailScreen(
            state = state,
            onEdit = viewModel::edit,
            onDelete = { viewModel.delete(onDeleted = navigator::back) },
            onBack = navigator::back,
        )
    }
}
