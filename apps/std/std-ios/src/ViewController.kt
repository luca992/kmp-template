package org.example.app.std.ios

import org.example.app.compose.composeViewController
import org.example.app.std.StdApp
import platform.UIKit.UIViewController

@Suppress("unused") // Called from Swift.
fun mainViewController(): UIViewController = composeViewController(StdApp)
