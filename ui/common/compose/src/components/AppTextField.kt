package org.example.app.compose.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.composeunstyled.Text
import com.composeunstyled.TextInput
import com.composeunstyled.UnstyledTextField
import org.example.app.compose.theme.AppColors
import org.example.app.compose.theme.AppPreview
import org.example.app.compose.theme.AppText
import org.example.app.compose.theme.color
import org.example.app.compose.theme.textStyle

@Composable
fun AppTextField(
    state: TextFieldState,
    placeholder: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    maxLength: Int? = null,
) {
    UnstyledTextField(
        state = state,
        modifier = modifier,
        textStyle = style,
        textColor = color(AppColors.Content),
        cursorBrush = SolidColor(color(AppColors.Accent)),
        lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
        inputTransformation = maxLength?.let(InputTransformation::maxLengthTrim),
        accessibilityLabel = placeholder,
    ) {
        TextInput(placeholder = { Text(placeholder, style = style, color = color(AppColors.ContentMuted)) })
    }
}

@Preview
@Composable
private fun AppTextFieldPreview() = AppPreview {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppTextField(rememberTextFieldState(), placeholder = "Title", style = textStyle(AppText.ScreenTitle), singleLine = true)
        AppTextField(rememberTextFieldState("Milk, eggs, bread"), placeholder = "Start writing", style = textStyle(AppText.Body))
    }
}
