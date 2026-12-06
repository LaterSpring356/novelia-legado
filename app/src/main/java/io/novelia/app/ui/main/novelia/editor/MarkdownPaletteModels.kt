package io.novelia.app.ui.main.novelia.editor

enum class PaletteProfile {
    Post,
    Comment,
}

object PaletteActionIds {
    const val Bold = "bold"
    const val Italic = "italic"
    const val Strikethrough = "strikethrough"
    const val Link = "link"
    const val InlineCode = "inline_code"
    const val CodeBlock = "code_block"
    const val Quote = "quote"
    const val Spoiler = "spoiler"
    const val Details = "details"
    const val UnorderedList = "ul"
    const val OrderedList = "ol"
    const val TaskList = "task_list"
    const val HorizontalRule = "hr"
    const val Heading = "heading"
    const val Table = "table"
    const val Image = "image"
}

sealed interface PaletteSpec {
    data class ToggleWrap(
        val before: String,
        val after: String,
        val placeholder: String,
        val placeholderRes: Int? = null,
    ) : PaletteSpec

    /** Toggle a single line prefix on selected lines (or the current line). */
    data class LinePrefix(
        val prefix: String,
    ) : PaletteSpec

    /**
     * Cycle line prefixes on the first selected line (and apply to all selected lines).
     * Empty string in [prefixes] means "no prefix" (strip known cycle prefixes).
     */
    data class LinePrefixCycle(
        val prefixes: List<String>,
    ) : PaletteSpec

    data class BlockFence(
        val openLine: String,
        val closeLine: String,
        val placeholder: String,
        val openLineRes: Int? = null,
        val placeholderRes: Int? = null,
    ) : PaletteSpec

    /**
     * @param selectStartOffset inclusive offset into [snippet] for new selection start
     * @param selectEndOffset exclusive offset into [snippet] for new selection end
     */
    data class InsertSnippet(
        val snippet: String,
        val selectStartOffset: Int,
        val selectEndOffset: Int,
        val snippetRes: Int? = null,
        val preferLeadingNewline: Boolean = false,
        val preferTrailingNewline: Boolean = false,
    ) : PaletteSpec
}

data class PaletteAction(
    val id: String,
    val labelRes: Int,
    val spec: PaletteSpec,
    /** When false, only [PaletteProfile.Post] includes this action. */
    val postOnly: Boolean = false,
)
