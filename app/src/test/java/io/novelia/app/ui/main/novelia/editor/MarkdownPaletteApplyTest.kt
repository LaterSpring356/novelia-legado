package io.novelia.app.ui.main.novelia.editor

import io.novelia.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownPaletteApplyTest {

    @Test
    fun toggleWrap_wrapsSelection() {
        val value = MarkdownEditorValue("hello", 0, 5)
        val next = MarkdownPaletteApply.apply(PaletteActionIds.Bold, value)
        assertEquals("**hello**", next.text)
        assertEquals(2, next.selectionStart)
        assertEquals(7, next.selectionEnd)
    }

    @Test
    fun toggleWrap_insertsPlaceholderWhenEmpty() {
        val value = MarkdownEditorValue("", 0, 0)
        val next = MarkdownPaletteApply.apply(PaletteActionIds.Bold, value)
        assertEquals("**bold**", next.text)
        assertEquals(2, next.selectionStart)
        assertEquals(6, next.selectionEnd)
    }

    @Test
    fun toggleWrap_unwrapsWhenAlreadyWrapped() {
        val value = MarkdownEditorValue("**hello**", 2, 7)
        val next = MarkdownPaletteApply.apply(PaletteActionIds.Bold, value)
        assertEquals("hello", next.text)
        assertEquals(0, next.selectionStart)
        assertEquals(5, next.selectionEnd)
    }

    @Test
    fun linePrefix_quote_toggles() {
        val value = MarkdownEditorValue("line", 0, 0)
        val quoted = MarkdownPaletteApply.apply(PaletteActionIds.Quote, value)
        assertEquals("> line", quoted.text)
        val unquoted = MarkdownPaletteApply.apply(PaletteActionIds.Quote, quoted.withCursor(2))
        assertEquals("line", unquoted.text)
    }

    @Test
    fun heading_cyclesPrefixes() {
        var value = MarkdownEditorValue("title", 0, 0)
        value = MarkdownPaletteApply.apply(PaletteActionIds.Heading, value)
        assertEquals("# title", value.text)
        value = MarkdownPaletteApply.apply(PaletteActionIds.Heading, value.withCursor(0))
        assertEquals("## title", value.text)
        value = MarkdownPaletteApply.apply(PaletteActionIds.Heading, value.withCursor(0))
        assertEquals("### title", value.text)
        value = MarkdownPaletteApply.apply(PaletteActionIds.Heading, value.withCursor(0))
        assertEquals("title", value.text)
    }

    @Test
    fun blockFence_codeBlock_emptySelection() {
        val value = MarkdownEditorValue("x", 1, 1)
        val next = MarkdownPaletteApply.apply(PaletteActionIds.CodeBlock, value)
        assertEquals("x\n```\n\n```", next.text)
        assertEquals(6, next.selectionStart)
        assertEquals(6, next.selectionEnd)
    }

    @Test
    fun insertSnippet_hr_and_table_and_image() {
        val hr = MarkdownPaletteApply.apply(
            PaletteActionIds.HorizontalRule,
            MarkdownEditorValue("a", 1, 1),
        )
        assertTrue(hr.text.contains("---"))
        assertTrue(hr.text.startsWith("a"))

        val table = MarkdownPaletteApply.apply(
            PaletteActionIds.Table,
            MarkdownEditorValue("", 0, 0),
        )
        assertTrue(table.text.contains("| Left |"))
        assertTrue(table.text.contains("| :- | :-: | -: |"))

        val image = MarkdownPaletteApply.apply(
            PaletteActionIds.Image,
            MarkdownEditorValue("", 0, 0),
        )
        assertEquals("![](url)", image.text)
        assertEquals(4, image.selectionStart)
        assertEquals(7, image.selectionEnd)
    }

    @Test
    fun link_usesSelectionAsTitle() {
        val value = MarkdownEditorValue("docs", 0, 4)
        val next = MarkdownPaletteApply.apply(PaletteActionIds.Link, value)
        assertEquals("[docs](url)", next.text)
        assertEquals(7, next.selectionStart)
        assertEquals(10, next.selectionEnd)
    }

    @Test
    fun link_and_table_useLocalizedResources() {
        val resolver: (Int) -> String = { id ->
            when (id) {
                R.string.ui_markdown_link_title -> "标题"
                R.string.ui_markdown_table_template -> "| 左对齐 | 居中 | 右对齐 |"
                else -> "unexpected"
            }
        }

        val link = MarkdownPaletteApply.apply(
            PaletteActionIds.Link,
            MarkdownEditorValue("", 0, 0),
            resolver,
        )
        assertEquals("[标题](url)", link.text)

        val table = MarkdownPaletteApply.apply(
            PaletteActionIds.Table,
            MarkdownEditorValue("", 0, 0),
            resolver,
        )
        assertTrue(table.text.contains("| 左对齐 | 居中 | 右对齐 |"))
    }

    @Test
    fun linePrefix_multiLine_and_empty() {
        val multi = MarkdownPaletteApply.apply(
            PaletteActionIds.Quote,
            MarkdownEditorValue("a\nb", 0, 3),
        )
        assertEquals("> a\n> b", multi.text)

        val empty = MarkdownPaletteApply.apply(
            PaletteActionIds.Quote,
            MarkdownEditorValue("", 0, 0),
        )
        assertEquals("> ", empty.text)
    }

    @Test
    fun unorderedList_doesNotStripTaskList() {
        val value = MarkdownEditorValue("- [ ] todo", 0, 0)
        val next = MarkdownPaletteApply.apply(PaletteActionIds.UnorderedList, value)
        assertEquals("- [ ] todo", next.text)
    }

    @Test
    fun italic_doesNotUnwrapBoldInner() {
        val value = MarkdownEditorValue("**hello**", 2, 7)
        val next = MarkdownPaletteApply.apply(PaletteActionIds.Italic, value)
        assertEquals("***hello***", next.text)
    }

    @Test
    fun commentProfile_excludesPostOnlyActions() {
        val ids = MarkdownPaletteCatalog.actionsFor(PaletteProfile.Comment).map { it.id }.toSet()
        assertFalse(ids.contains(PaletteActionIds.Heading))
        assertFalse(ids.contains(PaletteActionIds.Table))
        assertFalse(ids.contains(PaletteActionIds.Image))
        assertTrue(ids.contains(PaletteActionIds.Bold))
        assertTrue(ids.contains(PaletteActionIds.HorizontalRule))

        val postIds = MarkdownPaletteCatalog.actionsFor(PaletteProfile.Post).map { it.id }.toSet()
        assertTrue(postIds.contains(PaletteActionIds.Heading))
        assertTrue(postIds.contains(PaletteActionIds.Table))
        assertTrue(postIds.contains(PaletteActionIds.Image))
    }
}
