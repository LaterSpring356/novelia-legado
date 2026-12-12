// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.readaloud.resolve

/**
 * 本地零 AI 成本说话人解析器（Cast M3）：
 * 识别中文双引号/直角引号对话、单引号心声，并结合已知角色名与常见说话动词推断说话人。
 */
object LocalCharacterSpeakerResolver {

    enum class UtteranceKind {
        NARRATION,
        DIALOGUE,
        THOUGHT,
    }

    data class ResolvedParagraph(
        val paragraphIndex: Int,
        val text: String,
        val kind: UtteranceKind,
        val speakerName: String?,
    )

    private val dialoguePattern = Regex("[“「『\"]([^”」』\"]+)[”」』\"]")
    private val thoughtPattern = Regex("[‘']([^’']+)[’']")
    private val speechLeadVerbs = listOf("说道", "笑道", "问道", "答道", "喊道", "轻声说", "冷声道", "低声道", "说", "道", "问", "喊", "叫")

    fun resolveParagraphs(
        paragraphs: List<String>,
        knownCharacters: List<String>,
    ): List<ResolvedParagraph> {
        val sortedNames = knownCharacters.map { it.trim() }.filter { it.isNotEmpty() }.sortedByDescending { it.length }
        var lastSpeaker: String? = null
        return paragraphs.mapIndexed { index, raw ->
            val trimmed = raw.trim()
            val hasDialogue = dialoguePattern.containsMatchIn(trimmed)
            val hasThought = !hasDialogue && thoughtPattern.containsMatchIn(trimmed)
            val kind = when {
                hasDialogue -> UtteranceKind.DIALOGUE
                hasThought -> UtteranceKind.THOUGHT
                else -> UtteranceKind.NARRATION
            }
            val speaker = if (kind == UtteranceKind.NARRATION) {
                null
            } else {
                inferSpeaker(trimmed, sortedNames) ?: lastSpeaker
            }
            if (speaker != null) {
                lastSpeaker = speaker
            }
            ResolvedParagraph(
                paragraphIndex = index,
                text = raw,
                kind = kind,
                speakerName = speaker,
            )
        }
    }

    private fun inferSpeaker(paragraph: String, sortedNames: List<String>): String? {
        if (sortedNames.isEmpty()) return null
        val outsideQuotes = dialoguePattern.replace(paragraph, " ")
        for (name in sortedNames) {
            val idx = outsideQuotes.indexOf(name)
            if (idx >= 0) {
                val tail = outsideQuotes.substring(idx + name.length).take(12)
                if (speechLeadVerbs.any { tail.contains(it) }) {
                    return name
                }
            }
        }
        return sortedNames.firstOrNull { outsideQuotes.contains(it) }
    }
}
