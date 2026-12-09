package org.example.app.compose.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Shows [content] in the app theme on the app background, as the app shell does. */
@Composable
fun AppPreview(content: @Composable () -> Unit) {
    AppTheme {
        Box(Modifier.background(color(AppColors.Background))) { content() }
    }
}
