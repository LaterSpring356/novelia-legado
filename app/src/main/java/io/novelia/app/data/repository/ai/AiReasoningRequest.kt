// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository.ai

import io.novelia.app.domain.model.AiGenerateRequest
import io.novelia.app.domain.model.AiProtocol
import io.novelia.app.domain.model.AiReasoningLevel

private const val MIN_ANTHROPIC_THINKING_BUDGET = 1024
private const val DEFAULT_ANTHROPIC_MAX_TOKENS = 2048

/**
 * Xiaomi MiMo models enable thinking by default on official gateways.
 * Explicitly send `{"thinking":{"type":"disabled"}}` when reasoning is `OFF`,
 * and include a valid `budget_tokens < max_tokens` on `ANTHROPIC_MESSAGES` when enabled.
 */
internal fun AiGenerateRequest.mimoReasoningParameters(maxTokens: Int? = null): Map<String, Any?>? {
    val provider = model.provider
    val providerId = provider.id.lowercase()
    val baseUrl = provider.baseUrl.lowercase()
    val normalizedModelId = model.modelId.lowercase().substringAfterLast('/')
    val isMiMo = providerId == "xiaomi_mimo" ||
        providerId == "xiaomi_mimo_anthropic" ||
        "xiaomimimo.com" in baseUrl ||
        normalizedModelId.startsWith("mimo-")
    if (!isMiMo) return null
    if (provider.protocol !in setOf(AiProtocol.OPENAI_CHAT_COMPLETIONS, AiProtocol.ANTHROPIC_MESSAGES)) return null
    val level = params.reasoningLevel
    if (level == AiReasoningLevel.AUTO) return emptyMap()
    val thinking = buildMap<String, Any> {
        put("type", if (level == AiReasoningLevel.OFF) "disabled" else "enabled")
        if (level != AiReasoningLevel.OFF && provider.protocol == AiProtocol.ANTHROPIC_MESSAGES) {
            val effectiveMaxTokens = maxTokens?.takeIf { it > 0 }
                ?: params.maxOutputTokens?.takeIf { it > 0 }
                ?: model.maxOutputTokens.takeIf { it > 0 }
                ?: DEFAULT_ANTHROPIC_MAX_TOKENS
            resolveAnthropicThinkingBudget(level, effectiveMaxTokens)?.let {
                put("budget_tokens", it)
            }
        }
    }
    return mapOf("thinking" to thinking)
}

internal fun resolveAnthropicThinkingBudget(level: AiReasoningLevel, maxTokens: Int): Int? {
    if (level == AiReasoningLevel.OFF || level == AiReasoningLevel.AUTO) return null
    if (maxTokens <= 1) return null
    val desired = level.budgetTokens.coerceAtLeast(MIN_ANTHROPIC_THINKING_BUDGET)
    return if (maxTokens > MIN_ANTHROPIC_THINKING_BUDGET) {
        val upperBound = maxOf(MIN_ANTHROPIC_THINKING_BUDGET, maxTokens / 2).coerceAtMost(maxTokens - 1)
        desired.coerceIn(MIN_ANTHROPIC_THINKING_BUDGET, upperBound)
    } else {
        (maxTokens / 2).coerceIn(1, maxTokens - 1)
    }
}

internal fun MutableMap<String, Any?>.applyChatReasoning(request: AiGenerateRequest) {
    request.mimoReasoningParameters()?.let { putAll(it); return }
    val level = request.params.reasoningLevel
    if (hasReasoningCapability(request.model.capabilities) && level != AiReasoningLevel.AUTO) {
        this["reasoning_effort"] = level.toOpenAiEffort()
    }
}

internal fun MutableMap<String, Any?>.applyAnthropicReasoning(request: AiGenerateRequest) {
    request.mimoReasoningParameters(maxTokens = (this["max_tokens"] as? Number)?.toInt())?.let {
        putAll(it)
        if (request.params.reasoningLevel == AiReasoningLevel.OFF) {
            request.params.temperature?.let { value -> this["temperature"] = value }
        }
        return
    }
    val reasoningLevel = request.params.reasoningLevel
    if (hasReasoningCapability(request.model.capabilities)) {
        val thinking = buildMap<String, Any> {
            put("type", if (reasoningLevel == AiReasoningLevel.OFF) "disabled" else "adaptive")
            if (reasoningLevel != AiReasoningLevel.OFF) {
                put("display", "summarized")
            }
        }
        this["thinking"] = thinking
        if (reasoningLevel != AiReasoningLevel.OFF && reasoningLevel != AiReasoningLevel.AUTO) {
            this["output_config"] = mapOf("effort" to reasoningLevel.effort)
        }
    } else {
        request.params.temperature?.let { this["temperature"] = it }
    }
}
