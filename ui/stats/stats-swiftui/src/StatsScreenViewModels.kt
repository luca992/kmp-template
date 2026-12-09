package org.example.app.swiftui.stats

import org.example.app.presentation.stats.StatsUiState
import org.example.app.presentation.stats.StatsViewModel
import org.example.app.swiftui.ScreenViewModels
import org.example.app.swiftui.ViewModelState

@Suppress("unused") // Called from Swift.
fun ScreenViewModels.stats(): ViewModelState<StatsViewModel, StatsUiState> =
    viewModel<StatsViewModel>().let { ViewModelState(it, it.state) }
