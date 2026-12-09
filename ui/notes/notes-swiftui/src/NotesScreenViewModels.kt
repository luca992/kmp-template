package org.example.app.swiftui.notes

import org.example.app.presentation.notes.NoteDetailUiState
import org.example.app.presentation.notes.NoteDetailViewModel
import org.example.app.presentation.notes.NotesUiState
import org.example.app.presentation.notes.NotesViewModel
import org.example.app.swiftui.ScreenViewModels
import org.example.app.swiftui.ViewModelState

@Suppress("unused") // Called from Swift.
fun ScreenViewModels.notes(): ViewModelState<NotesViewModel, NotesUiState> =
    viewModel<NotesViewModel>().let { ViewModelState(it, it.state) }

@Suppress("unused") // Called from Swift.
fun ScreenViewModels.noteDetail(noteId: String): ViewModelState<NoteDetailViewModel, NoteDetailUiState> =
    assistedViewModel<NoteDetailViewModel, NoteDetailViewModel.Factory> { create(noteId) }.let { ViewModelState(it, it.state) }
