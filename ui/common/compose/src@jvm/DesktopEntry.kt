package org.example.app.compose

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

fun runDesktopApp(variant: AppVariant) {
    // Names the macOS application menu, which otherwise shows "java". It must be set before AWT starts. The Dock
    // still says "java" for any app outside an app bundle; the packaged installer's app takes the app's name.
    System.setProperty("apple.awt.application.name", variant.graph.config.appName)
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = variant.graph.config.appName,
            state = rememberWindowState(width = 420.dp, height = 820.dp),
        ) {
            variant.Content()
        }
    }
}
