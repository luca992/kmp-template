package org.example.app.compose.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.composeunstyled.Text
import com.composeunstyled.UnstyledButton
import com.composeunstyled.UnstyledHorizontalSeparator
import org.example.app.compose.theme.AppColors
import org.example.app.compose.theme.AppPreview
import org.example.app.compose.theme.AppText
import org.example.app.compose.theme.color
import org.example.app.compose.theme.textStyle

@Composable
fun <T> TabBar(
    tabs: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    /** Applied inside the bar's background, for system insets the bar should extend under. */
    contentModifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().background(color(AppColors.Surface))) {
        UnstyledHorizontalSeparator(color = color(AppColors.Outline))
        Row(contentModifier.fillMaxWidth()) {
            tabs.forEach { tab ->
                val isSelected = tab == selected
                UnstyledButton(
                    onClick = { onSelect(tab) },
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        label(tab),
                        style = textStyle(AppText.Body),
                        fontWeight = if (isSelected) SemiBold else Normal,
                        color = color(if (isSelected) AppColors.Accent else AppColors.ContentMuted),
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun TabBarPreview() = AppPreview {
    TabBar(tabs = ["Notes", "Stats"], selected = "Notes", label = { it }, onSelect = {})
}
