package org.example.app.pro.ios

import org.example.app.compose.composeViewController
import org.example.app.pro.ProApp
import platform.UIKit.UIViewController

@Suppress("unused") // Called from Swift.
fun mainViewController(): UIViewController = composeViewController(ProApp)
