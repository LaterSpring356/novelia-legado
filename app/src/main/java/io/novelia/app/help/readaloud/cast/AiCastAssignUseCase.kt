// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.readaloud.cast

import com.google.gson.JsonParser
import io.novelia.app.domain.gateway.AiProfileGateway
import io.novelia.app.domain.gateway.AiTextGateway
import io.novelia.app.domain.model.AiGenerateRequest
import io.novelia.app.domain.model.AiMessage
import io.novelia.app.domain.model.AiMessageRole
import io.novelia.app.domain.model.AiReasoningLevel
import io.novelia.app.domain.model.AiTaskType

data class AiCastAssignmentItem(
    val paragraphIndex: Int,
    val speakerName: String,
    val poolLabel: String = "",
    val isThought: Boolean = false,
)

/**
 * AI 多角色识别用例（Cast M3）：
 * 复用 Novelia 现有 [AiProfileGateway] 与 [AiTextGateway]，对章节段落输出结构化说话人 JSON，
 * 支持宽容去除 Markdown 代码块围栏与脏条目过滤。
 */
class AiCastAssignUseCase(
    private val aiProfileGateway: AiProfileGateway,
    private val aiTextGateway: AiTextGateway,
) {

    suspend fun analyzeChapter(
        paragraphs: List<String>,
        availablePools: List<String>,
        knownCharacters: List<String> = emptyList(),
    ): Result<List<AiCastAssignmentItem>> = runCatching {
        val preset = aiProfileGateway.getTaskPreset(AiTaskType.CHAT)
            ?: aiProfileGateway.getTaskPreset(AiTaskType.TRANSLATE_CHAPTER)
            ?: error("请先在 AI 设置中配置默认模型")
        val numbered = paragraphs.mapIndexed { idx, line -> "[$idx] ${line.trim()}" }.joinToString("\n")
        val prompt = buildString {
            appendLine("Identify the speaker for dialogue/thought paragraphs in this novel chapter.")
            appendLine("Return ONLY a JSON array of objects: [{\"index\":0,\"speaker\":\"Name\",\"pool\":\"PoolLabel\",\"thought\":false}].")
            if (availablePools.isNotEmpty()) {
                appendLine("Allowed pool labels: ${availablePools.joinToString(", ")}")
            }
            if (knownCharacters.isNotEmpty()) {
                appendLine("Known characters: ${knownCharacters.joinToString(", ")}")
            }
            appendLine("Chapter paragraphs:")
            append(numbered.take(8000))
        }
        val request = AiGenerateRequest(
            model = preset.model,
            messages = listOf(
                AiMessage(AiMessageRole.SYSTEM, "You are a strict JSON extractor for novel character dialogue attribution."),
                AiMessage(AiMessageRole.USER, prompt),
            ),
            params = preset.params.copy(reasoningLevel = AiReasoningLevel.OFF, temperature = 0.1f),
        )
        val rawText = aiTextGateway.generate(request).getOrThrow().text
        parseAssignmentJson(rawText, paragraphs.size)
    }

    companion object {
        fun parseAssignmentJson(rawText: String, paragraphCount: Int): List<AiCastAssignmentItem> {
            val cleaned = rawText.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = cleaned.indexOf('[')
            val end = cleaned.lastIndexOf(']')
            if (start < 0 || end <= start) return emptyList()
            val array = runCatching {
                JsonParser.parseString(cleaned.substring(start, end + 1)).asJsonArray
            }.getOrNull() ?: return emptyList()
            val result = ArrayList<AiCastAssignmentItem>()
            for (elem in array) {
                if (!elem.isJsonObject) continue
                val obj = elem.asJsonObject
                val idx = runCatching { obj.get("index")?.asInt }.getOrNull() ?: continue
                if (idx !in 0 until paragraphCount) continue
                val speaker = runCatching { obj.get("speaker")?.asString?.trim() }.getOrNull().orEmpty()
                if (speaker.isEmpty()) continue
                val pool = runCatching { obj.get("pool")?.asString?.trim() }.getOrNull().orEmpty()
                val thought = runCatching { obj.get("thought")?.asBoolean }.getOrNull() ?: false
                result += AiCastAssignmentItem(idx, speaker, pool, thought)
            }
            return result
        }
    }
}
