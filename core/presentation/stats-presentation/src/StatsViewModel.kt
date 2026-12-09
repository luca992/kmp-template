package org.example.app.presentation.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import org.example.app.domain.note.Note
import org.example.app.domain.note.NoteRepository

data class StatsUiState(
    val noteCount: Int,
    val wordCount: Int,
)

@ContributesIntoMap(AppScope::class)
@ViewModelKey
@Inject
class StatsViewModel(repository: NoteRepository) : ViewModel() {
    val state: StateFlow<StatsUiState> = repository.notes
        .map { notes -> StatsUiState(noteCount = notes.size, wordCount = notes.sumOf(Note::wordCount)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState(noteCount = 0, wordCount = 0))
}

private fun Note.wordCount(): Int =
    "$title $body".split(Regex("\\s+")).count(String::isNotBlank)
