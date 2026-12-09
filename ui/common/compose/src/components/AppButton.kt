package org.example.app.compose.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.composeunstyled.Text
import com.composeunstyled.UnstyledButton
import com.composeunstyled.theme.ThemeToken
import org.example.app.compose.theme.AppColors
import org.example.app.compose.theme.AppPreview
import org.example.app.compose.theme.AppText
import org.example.app.compose.theme.color
import org.example.app.compose.theme.textStyle

enum class ButtonEmphasis(val container: ThemeToken<Color>, val content: ThemeToken<Color>) {
    Primary(AppColors.Accent, AppColors.OnAccent),
    Quiet(AppColors.Surface, AppColors.Accent),
}

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasis: ButtonEmphasis = Primary,
) {
    val shape = RoundedCornerShape(10.dp)
    UnstyledButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        modifier = modifier.clip(shape).background(color(emphasis.container), shape),
    ) {
        Text(text, style = textStyle(AppText.Body), fontWeight = SemiBold, color = color(emphasis.content))
    }
}

@Preview
@Composable
private fun AppButtonPreview() = AppPreview {
    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppButton(text = "New", onClick = {})
        AppButton(text = "Back", onClick = {}, emphasis = Quiet)
    }
}
