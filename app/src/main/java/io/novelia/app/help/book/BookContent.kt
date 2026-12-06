package io.novelia.app.help.book

import io.novelia.app.data.entities.ReplaceRule

data class BookContent(
    val sameTitleRemoved: Boolean,
    val textList: List<String>,
    //起效的替换规则
    val effectiveReplaceRules: List<ReplaceRule>?,
    /** 辅字段落（双语辅行）在 [textList] 中的下标：新渲染管线的弱化样式依据。 */
    val secondaryParagraphIndexes: Set<Int> = emptySet()
) {

    override fun toString(): String {
        return textList.joinToString("\n")
    }

}

