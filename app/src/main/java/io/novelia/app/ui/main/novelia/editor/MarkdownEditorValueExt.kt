package io.novelia.app.ui.main.novelia.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

fun MarkdownEditorValue.toTextFieldValue(): TextFieldValue =
    TextFieldValue(
        text = text,
        selection = TextRange(selectionStart.coerceIn(0, text.length), selectionEnd.coerceIn(0, text.length)),
    )

fun TextFieldValue.toMarkdownEditorValue(): MarkdownEditorValue =
    MarkdownEditorValue(
        text = text,
        selectionStart = selection.min,
        selectionEnd = selection.max,
    )