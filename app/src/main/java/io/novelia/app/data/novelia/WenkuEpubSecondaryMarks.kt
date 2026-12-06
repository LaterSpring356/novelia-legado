package io.novelia.app.data.novelia

import org.jsoup.nodes.Element
import org.jsoup.select.Elements

/**
 * 文库组装 EPUB 用 `style="opacity:0.4;"` 标次行（auto-novel ZhJp/JpZh）。
 * 转成 [NOVELIA_SECONDARY_MARK]，与网络书 Assembler 共用主辅字排版。
 */
object WenkuEpubSecondaryMarks {

    private val opacityValueRegex =
        Regex("""opacity\s*:\s*([0-9]*\.?[0-9]+)""", RegexOption.IGNORE_CASE)

    fun isDimmedOpacity(style: String): Boolean {
        if (style.isBlank()) return false
        val value = opacityValueRegex.find(style)?.groupValues?.getOrNull(1)
            ?.toFloatOrNull()
            ?: return false
        return value < 0.999f
    }

    /** 就地：opacity 次行文本前插入 [NOVELIA_SECONDARY_MARK] */
    fun markOpacitySecondary(root: Elements) {
        root.select("[style*=opacity]").forEach { el ->
            if (!isDimmedOpacity(el.attr("style"))) return@forEach
            prependMark(el)
        }
    }

    fun markOpacitySecondary(root: Element) {
        markOpacitySecondary(Elements(root))
    }

    private fun prependMark(el: Element) {
        val textNode = el.textNodes().firstOrNull { it.text().isNotBlank() }
        if (textNode != null) {
            val raw = textNode.text()
            if (!raw.startsWith(NOVELIA_SECONDARY_MARK)) {
                textNode.text(NOVELIA_SECONDARY_MARK + raw)
            }
            return
        }
        val own = el.ownText()
        if (own.isNotBlank() && !own.startsWith(NOVELIA_SECONDARY_MARK)) {
            el.prependText(NOVELIA_SECONDARY_MARK)
        }
    }
}
