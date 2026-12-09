package org.example.app.compose.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.composeunstyled.Text
import org.example.app.compose.components.ScreenHeader
import org.example.app.compose.theme.AppColors
import org.example.app.compose.theme.AppPreview
import org.example.app.compose.theme.AppText
import org.example.app.compose.theme.color
import org.example.app.compose.theme.textStyle
import org.example.app.presentation.stats.StatsUiState

@Composable
fun StatsScreen(state: StatsUiState) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "Stats")
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatTile(label = "Notes", value = state.noteCount, modifier = Modifier.weight(1f))
            StatTile(label = "Words", value = state.wordCount, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatTile(label: String, value: Int, modifier: Modifier = Modifier) {
    Column(
        modifier.background(color(AppColors.Surface), RoundedCornerShape(12.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(value.toString(), style = textStyle(AppText.ScreenTitle))
        Text(label, style = textStyle(AppText.Caption), color = color(AppColors.ContentMuted))
    }
}

@Preview
@Composable
private fun StatsScreenPreview() = AppPreview { StatsScreen(StatsUiState(noteCount = 12, wordCount = 348)) }
