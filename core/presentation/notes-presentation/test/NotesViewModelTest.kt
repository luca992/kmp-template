package org.example.app.presentation.notes

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.example.app.domain.config.AppConfig
import org.example.app.domain.note.Note
import org.example.app.domain.note.NoteLimits
import org.example.app.domain.note.NoteRepository
import org.example.app.domain.note.usecase.CreateNoteUseCase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun summariesNameUntitledNotesAndPreviewTheFirstNonBlankLine() = runTest {
        val repository = InMemoryNoteRepository(
            Note(id = "1", title = "", body = "\n\nFirst line\nSecond line", updatedAt = Instant.DISTANT_PAST),
        )
        val viewModel = NotesViewModel(repository, CreateNoteUseCase(repository, sync = {}), AppConfig(appName = "Notes", applicationId = "test"))

        val summary = viewModel.state.first { it.notes.isNotEmpty() }.notes.single()

        assertEquals(NoteSummary(id = "1", title = NoteSummary.UNTITLED, preview = "First line"), summary)
    }

    @Test
    fun atTheNoteLimitCreatingANoteIsReplacedByAnExplanation() = runTest {
        val notes = Array(NoteLimits.MAX_NOTES) { Note(id = "$it", title = "", body = "", updatedAt = Instant.DISTANT_PAST) }
        val repository = InMemoryNoteRepository(*notes)
        val viewModel = NotesViewModel(repository, CreateNoteUseCase(repository, sync = {}), AppConfig(appName = "Notes", applicationId = "test"))
        var created = false

        viewModel.createNote { created = true }

        assertEquals(false, created)
        assertNotNull(viewModel.state.first { it.notes.isNotEmpty() }.noteLimitMessage)
    }
}

private class InMemoryNoteRepository(vararg initial: Note) : NoteRepository {
    override val notes: Flow<List<Note>>
        field = MutableStateFlow(initial.toList())

    override fun note(id: String): Flow<Note?> = notes.map { current -> current.firstOrNull { it.id == id } }

    override suspend fun count(): Long = notes.value.size.toLong()

    override suspend fun create(): Note = error("Not used")

    override suspend fun update(id: String, title: String, body: String) =
        notes.update { current -> current.map { if (it.id == id) it.copy(title = title, body = body) else it } }

    override suspend fun delete(id: String) = notes.update { current -> current.filterNot { it.id == id } }
}
