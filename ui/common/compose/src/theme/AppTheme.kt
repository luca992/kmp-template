package org.example.app.compose.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.composeunstyled.platformtheme.buildPlatformTheme
import com.composeunstyled.platformtheme.heading5
import com.composeunstyled.platformtheme.heading7
import com.composeunstyled.platformtheme.text3
import com.composeunstyled.platformtheme.text4
import com.composeunstyled.platformtheme.textStyles
import com.composeunstyled.theme.Theme
import com.composeunstyled.theme.ThemeProperty
import com.composeunstyled.theme.ThemeToken

object AppColors {
    internal val property = ThemeProperty<Color>("app_colors")
    val Background = ThemeToken<Color>("background")
    val Surface = ThemeToken<Color>("surface")
    val Content = ThemeToken<Color>("content")
    val ContentMuted = ThemeToken<Color>("content_muted")
    val Accent = ThemeToken<Color>("accent")
    val OnAccent = ThemeToken<Color>("on_accent")
    val Outline = ThemeToken<Color>("outline")
    val Positive = ThemeToken<Color>("positive")
    val Warning = ThemeToken<Color>("warning")
}

/** Semantic aliases for the platform theme's type scale. */
object AppText {
    val ScreenTitle: ThemeToken<TextStyle> = heading7
    val RowTitle: ThemeToken<TextStyle> = heading5
    val Body: ThemeToken<TextStyle> = text4
    val Caption: ThemeToken<TextStyle> = text3
}

@Composable
fun color(token: ThemeToken<Color>): Color = Theme[AppColors.property][token]

@Composable
fun textStyle(token: ThemeToken<TextStyle>): TextStyle = Theme[textStyles][token]

private val lightColors = mapOf(
    AppColors.Background to Color(0xFFF6F6F4),
    AppColors.Surface to Color(0xFFFFFFFF),
    AppColors.Content to Color(0xFF1B1B1A),
    AppColors.ContentMuted to Color(0xFF6E6E69),
    AppColors.Accent to Color(0xFF2F5BEA),
    AppColors.OnAccent to Color(0xFFFFFFFF),
    AppColors.Outline to Color(0xFFE2E2DE),
    AppColors.Positive to Color(0xFF2E7D32),
    AppColors.Warning to Color(0xFFB25E00),
)

private val darkColors = mapOf(
    AppColors.Background to Color(0xFF121212),
    AppColors.Surface to Color(0xFF1E1E1E),
    AppColors.Content to Color(0xFFEDEDEA),
    AppColors.ContentMuted to Color(0xFF9B9B96),
    AppColors.Accent to Color(0xFF7C9BFF),
    AppColors.OnAccent to Color(0xFF0B1238),
    AppColors.Outline to Color(0xFF2C2C2A),
    AppColors.Positive to Color(0xFF7CC784),
    AppColors.Warning to Color(0xFFF0A04B),
)

val AppTheme = buildPlatformTheme {
    val colors = if (isSystemInDarkTheme()) darkColors else lightColors
    properties[AppColors.property] = colors
    defaultContentColor = colors.getValue(AppColors.Content)
}
