package org.example.app.compose

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

fun runDesktopApp(variant: AppVariant) = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = variant.graph.config.appName,
        state = rememberWindowState(width = 420.dp, height = 820.dp),
    ) {
        variant.Content()
    }
}
