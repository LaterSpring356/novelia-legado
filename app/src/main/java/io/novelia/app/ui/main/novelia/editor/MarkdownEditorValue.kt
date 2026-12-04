package io.novelia.app.ui.main.novelia.editor

/**
 * Selection-aware markdown body for palette surgery.
 * UI maps to/from [androidx.compose.ui.text.input.TextFieldValue].
 */
data class MarkdownEditorValue(
    val text: String = "",
    val selectionStart: Int = 0,
    val selectionEnd: Int = 0,
) {
    val selectionMin: Int
        get() = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)

    val selectionMax: Int
        get() = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)

    val hasSelection: Boolean
        get() = selectionMin != selectionMax

    val selectedText: String
        get() = text.substring(selectionMin, selectionMax)

    fun withCursor(index: Int): MarkdownEditorValue {
        val i = index.coerceIn(0, text.length)
        return copy(selectionStart = i, selectionEnd = i)
    }

    fun withSelection(start: Int, end: Int): MarkdownEditorValue {
        return copy(
            selectionStart = start.coerceIn(0, text.length),
            selectionEnd = end.coerceIn(0, text.length),
        )
    }

    companion object {
        fun atEnd(text: String): MarkdownEditorValue =
            MarkdownEditorValue(text = text, selectionStart = text.length, selectionEnd = text.length)

        fun fromText(text: String): MarkdownEditorValue = atEnd(text)
    }
}