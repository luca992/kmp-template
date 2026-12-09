package org.example.app.html.stats

import androidx.compose.runtime.Composable
import org.example.app.html.components.ScreenHeader
import org.example.app.presentation.stats.StatsUiState
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Text

@Composable
fun StatsScreen(state: StatsUiState) {
    ScreenHeader(title = "Stats")
    Div({ classes("tiles") }) {
        StatTile(label = "Notes", value = state.noteCount)
        StatTile(label = "Words", value = state.wordCount)
    }
}

@Composable
private fun StatTile(label: String, value: Int) {
    Div({ classes("tile") }) {
        Div({ classes("tile-value") }) { Text(value.toString()) }
        Div({ classes("tile-label") }) { Text(label) }
    }
}
