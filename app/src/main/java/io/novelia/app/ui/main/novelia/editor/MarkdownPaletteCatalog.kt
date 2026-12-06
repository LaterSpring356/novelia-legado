package io.novelia.app.ui.main.novelia.editor

import io.novelia.app.R

object MarkdownPaletteCatalog {
    val allActions: List<PaletteAction> = listOf(
        PaletteAction(
            id = PaletteActionIds.Bold,
            labelRes = R.string.markdown_bold,
            spec = PaletteSpec.ToggleWrap(
                before = "**",
                after = "**",
                placeholder = "bold",
                placeholderRes = R.string.markdown_bold,
            ),
        ),
        PaletteAction(
            id = PaletteActionIds.Italic,
            labelRes = R.string.markdown_italic,
            spec = PaletteSpec.ToggleWrap(
                before = "*",
                after = "*",
                placeholder = "italic",
                placeholderRes = R.string.markdown_italic,
            ),
        ),
        PaletteAction(
            id = PaletteActionIds.Strikethrough,
            labelRes = R.string.markdown_strikethrough,
            spec = PaletteSpec.ToggleWrap(
                before = "~~",
                after = "~~",
                placeholder = "strikethrough",
                placeholderRes = R.string.markdown_strikethrough,
            ),
        ),
        PaletteAction(
            id = PaletteActionIds.Link,
            labelRes = R.string.markdown_link,
            spec = PaletteSpec.InsertSnippet(
                snippet = "[title](url)",
                selectStartOffset = 1,
                selectEndOffset = 3,
            ),
        ),
        PaletteAction(
            id = PaletteActionIds.Spoiler,
            labelRes = R.string.markdown_spoiler,
            spec = PaletteSpec.ToggleWrap(
                before = "!!",
                after = "!!",
                placeholder = "spoiler",
                placeholderRes = R.string.markdown_spoiler,
            ),
        ),
        PaletteAction(
            id = PaletteActionIds.Details,
            labelRes = R.string.markdown_details,
            spec = PaletteSpec.BlockFence(
                openLine = "::: details Click to expand",
                closeLine = ":::",
                placeholder = "Collapsed content",
                openLineRes = R.string.markdown_details_open,
                placeholderRes = R.string.markdown_details_placeholder,
            ),
        ),
        PaletteAction(
            id = PaletteActionIds.InlineCode,
            labelRes = R.string.markdown_inline_code,
            spec = PaletteSpec.ToggleWrap(before = "`", after = "`", placeholder = "code"),
        ),
        PaletteAction(
            id = PaletteActionIds.CodeBlock,
            labelRes = R.string.markdown_code_block,
            spec = PaletteSpec.BlockFence(
                openLine = "```",
                closeLine = "```",
                placeholder = "",
            ),
        ),
        PaletteAction(
            id = PaletteActionIds.Quote,
            labelRes = R.string.markdown_quote,
            spec = PaletteSpec.LinePrefix(prefix = "> "),
        ),
        PaletteAction(
            id = PaletteActionIds.UnorderedList,
            labelRes = R.string.markdown_unordered_list,
            spec = PaletteSpec.LinePrefix(prefix = "- "),
        ),
        PaletteAction(
            id = PaletteActionIds.OrderedList,
            labelRes = R.string.markdown_ordered_list,
            spec = PaletteSpec.LinePrefix(prefix = "1. "),
        ),
        PaletteAction(
            id = PaletteActionIds.TaskList,
            labelRes = R.string.markdown_task_list,
            spec = PaletteSpec.LinePrefix(prefix = "- [ ] "),
        ),
        PaletteAction(
            id = PaletteActionIds.HorizontalRule,
            labelRes = R.string.markdown_horizontal_rule,
            spec = PaletteSpec.InsertSnippet(
                snippet = "---",
                selectStartOffset = 3,
                selectEndOffset = 3,
                preferLeadingNewline = true,
                preferTrailingNewline = true,
            ),
        ),
        PaletteAction(
            id = PaletteActionIds.Heading,
            labelRes = R.string.markdown_heading,
            postOnly = true,
            spec = PaletteSpec.LinePrefixCycle(
                prefixes = listOf("# ", "## ", "### ", ""),
            ),
        ),
        PaletteAction(
            id = PaletteActionIds.Table,
            labelRes = R.string.markdown_table,
            postOnly = true,
            spec = PaletteSpec.InsertSnippet(
                snippet = TABLE_TEMPLATE,
                selectStartOffset = 2,
                selectEndOffset = 5,
                snippetRes = R.string.ui_markdown_table_template,
                preferLeadingNewline = true,
                preferTrailingNewline = true,
            ),
        ),
        PaletteAction(
            id = PaletteActionIds.Image,
            labelRes = R.string.markdown_image,
            postOnly = true,
            spec = PaletteSpec.InsertSnippet(
                snippet = "![](url)",
                selectStartOffset = 4,
                selectEndOffset = 7,
                preferLeadingNewline = true,
            ),
        ),
    )

    private val byId: Map<String, PaletteAction> = allActions.associateBy { it.id }

    fun action(id: String): PaletteAction? = byId[id]

    fun actionsFor(profile: PaletteProfile): List<PaletteAction> = when (profile) {
        PaletteProfile.Post -> allActions
        PaletteProfile.Comment -> allActions.filterNot { it.postOnly }
    }

    /**
     * Visual groups for the toolbar (inline → structure → insert).
     * Order is independent of [allActions] registration order.
     */
    fun groupsFor(profile: PaletteProfile): List<List<PaletteAction>> {
        val allowed = actionsFor(profile).associateBy { it.id }
        fun pick(vararg ids: String): List<PaletteAction> =
            ids.mapNotNull { allowed[it] }

        return listOf(
            pick(
                PaletteActionIds.Bold,
                PaletteActionIds.Italic,
                PaletteActionIds.Strikethrough,
                PaletteActionIds.InlineCode,
            ),
            pick(
                PaletteActionIds.Heading,
                PaletteActionIds.Quote,
                PaletteActionIds.UnorderedList,
                PaletteActionIds.OrderedList,
                PaletteActionIds.TaskList,
                PaletteActionIds.CodeBlock,
                PaletteActionIds.Details,
            ),
            pick(
                PaletteActionIds.Link,
                PaletteActionIds.Image,
                PaletteActionIds.Spoiler,
                PaletteActionIds.HorizontalRule,
                PaletteActionIds.Table,
            ),
        ).filter { it.isNotEmpty() }
    }

    private const val TABLE_TEMPLATE =
        "| Left | Center | Right |\n" +
            "| :- | :-: | -: |\n" +
            "| Text | Text | Text |\n" +
            "| Text | Text | Text |"
}
