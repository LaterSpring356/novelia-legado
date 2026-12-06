package io.novelia.app.data.novelia

/**
 * Shared bilingual text helpers for assembler output and reader layout.
 */
object NoveliaBilingualText {

    fun stripLeadingIndent(text: String): String {
        return text.trimStart { it.code <= 0x20 || it == '　' }
    }

    /**
     * Keep the secondary mark, but drop leftover fullwidth/ASCII indent that
     * would otherwise stack on top of the mirrored primary indent.
     */
    fun normalizeSecondaryParagraph(paragraph: String): String {
        if (!paragraph.startsWith(NOVELIA_SECONDARY_MARK)) return paragraph
        val body = stripLeadingIndent(paragraph.removePrefix(NOVELIA_SECONDARY_MARK))
        return if (body.isEmpty()) "" else NOVELIA_SECONDARY_MARK + body
    }
}
