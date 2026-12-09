package org.example.app.compose.notes

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.PolymorphicModuleBuilder
import kotlinx.serialization.modules.subclass
import org.example.app.compose.AppFeature
import org.example.app.compose.AppTab
import org.example.app.compose.navigation.AppNavigator
import org.example.app.presentation.notes.NoteDetailViewModel
import org.example.app.presentation.notes.NotesViewModel

@Serializable
data object NotesRoute : NavKey

@Serializable
data class NoteRoute(val noteId: String) : NavKey

/** The notes list, the app's first tab, and each note's editor. */
@ContributesIntoSet(AppScope::class)
@Inject
@Suppress("unused") // Used by Metro.
class NotesFeature : AppFeature {
    override val tab = AppTab(title = "Notes", route = NotesRoute, order = 0)

    override fun PolymorphicModuleBuilder<NavKey>.registerRoutes() {
        subclass(NotesRoute::class, NotesRoute.serializer())
        subclass(NoteRoute::class, NoteRoute.serializer())
    }

    override fun EntryProviderScope<NavKey>.registerEntries(navigator: AppNavigator) {
        entry<NotesRoute> {
            val viewModel = metroViewModel<NotesViewModel>()
            val state by viewModel.state.collectAsStateWithLifecycle()
            NotesScreen(
                state = state,
                onNoteClick = { noteId -> navigator.open(NoteRoute(noteId)) },
                onCreateNote = { viewModel.createNote { noteId -> navigator.open(NoteRoute(noteId)) } },
            )
        }
        entry<NoteRoute> { route ->
            val viewModel = assistedMetroViewModel<NoteDetailViewModel, NoteDetailViewModel.Factory> {
                create(route.noteId)
            }
            val state by viewModel.state.collectAsStateWithLifecycle()
            NoteDetailScreen(
                state = state,
                onEdit = viewModel::edit,
                onDelete = { viewModel.delete(onDeleted = navigator::back) },
                onBack = navigator::back,
            )
        }
    }
}
