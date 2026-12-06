package io.novelia.app.ui.widget.components.text

import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParagraphImageTest {

    @Test
    fun `gfm wraps a lone image in a paragraph`() {
        val markdown = "![](https://p.sda1.dev/34/abc/image.png)"
        val tree = MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(markdown)
        val paragraph = findFirst(tree, MarkdownElementTypes.PARAGRAPH)
        val image = findFirst(tree, MarkdownElementTypes.IMAGE)
        assertTrue(paragraph != null)
        assertTrue(image != null)
        assertTrue(image!!.parent === paragraph)
    }

    @Test
    fun `groups a paragraph that is only an image`() {
        val markdown = "![](https://p.sda1.dev/34/abc/image.png)"
        val tree = MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(markdown)
        val paragraph = requireNotNull(findFirst(tree, MarkdownElementTypes.PARAGRAPH))
        val segments = groupMarkdownParagraphChildren(paragraph.children)
        assertEquals(1, segments.filterIsInstance<MarkdownParagraphSegment.Image>().size)
        assertTrue(segments.filterIsInstance<MarkdownParagraphSegment.Text>().all { segment ->
            segment.children.all { markdown.substring(it.startOffset, it.endOffset).isBlank() }
        })
    }

    @Test
    fun `splits text around an inline image`() {
        val markdown = "封面 ![alt](https://p.sda1.dev/a.png) 下文"
        val tree = MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(markdown)
        val paragraph = requireNotNull(findFirst(tree, MarkdownElementTypes.PARAGRAPH))
        val segments = groupMarkdownParagraphChildren(paragraph.children)
            .filterNot { it is MarkdownParagraphSegment.Text && it.children.all { child -> markdown.substring(child.startOffset, child.endOffset).isBlank() } }
        assertEquals(3, segments.size)
        assertTrue(segments[0] is MarkdownParagraphSegment.Text)
        assertTrue(segments[1] is MarkdownParagraphSegment.Image)
        assertTrue(segments[2] is MarkdownParagraphSegment.Text)
    }

    private fun findFirst(node: ASTNode, type: org.intellij.markdown.IElementType): ASTNode? {
        if (node.type == type) return node
        node.children.forEach { child ->
            findFirst(child, type)?.let { return it }
        }
        return null
    }
}
