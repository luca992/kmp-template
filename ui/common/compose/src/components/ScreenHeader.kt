package org.example.app.compose.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.composeunstyled.Text
import org.example.app.compose.theme.AppPreview
import org.example.app.compose.theme.AppText
import org.example.app.compose.theme.textStyle

@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (onBack != null) {
            AppButton(text = "Back", onClick = onBack, emphasis = Quiet)
        }
        Text(title, style = textStyle(AppText.ScreenTitle), modifier = Modifier.weight(1f), maxLines = 1)
        actions()
    }
}

@Preview
@Composable
private fun ScreenHeaderPreview() = AppPreview {
    Column {
        ScreenHeader(title = "Notes", actions = { AppButton(text = "New", onClick = {}) })
        ScreenHeader(title = "Groceries", onBack = {})
    }
}
