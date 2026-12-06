package io.novelia.app.ui.widget.components.text

import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode

internal sealed interface MarkdownParagraphSegment {
    data class Text(val children: List<ASTNode>) : MarkdownParagraphSegment
    data class Image(val node: ASTNode) : MarkdownParagraphSegment
}

internal fun groupMarkdownParagraphChildren(children: List<ASTNode>): List<MarkdownParagraphSegment> {
    if (children.isEmpty()) return emptyList()
    val segments = ArrayList<MarkdownParagraphSegment>(children.size)
    val textBuffer = ArrayList<ASTNode>()
    fun flushText() {
        if (textBuffer.isEmpty()) return
        segments += MarkdownParagraphSegment.Text(textBuffer.toList())
        textBuffer.clear()
    }
    for (child in children) {
        if (child.type == MarkdownElementTypes.IMAGE) {
            flushText()
            segments += MarkdownParagraphSegment.Image(child)
        } else {
            textBuffer += child
        }
    }
    flushText()
    return segments
}
