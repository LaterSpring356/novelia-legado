// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.data.repository.ai

import io.novelia.app.domain.model.AiGenerateRequest
import io.novelia.app.domain.model.AiGenerationParams
import io.novelia.app.domain.model.AiMessage
import io.novelia.app.domain.model.AiMessageRole
import io.novelia.app.domain.model.AiModelConfig
import io.novelia.app.domain.model.AiProtocol
import io.novelia.app.domain.model.AiProviderConfig
import io.novelia.app.domain.model.AiReasoningLevel
import io.novelia.app.help.MimoEndpoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MimoAiRoutingAndThinkingTest {

    @Test
    fun rewritesOfficialHostsByKeyPrefixAndPreservesCustomProxies() {
        assertEquals(
            "https://token-plan-cn.xiaomimimo.com/v1",
            resolveOpenAiCompatibleBaseUrl("https://api.xiaomimimo.com/v1/chat/completions", "tp-123"),
        )
        assertEquals(
            "https://api.xiaomimimo.com/anthropic",
            resolveAnthropicCompatibleBaseUrl("https://token-plan-cn.xiaomimimo.com/anthropic/v1/messages", "sk-456"),
        )
        assertEquals(
            "https://custom-proxy.example.com/v1",
            resolveOpenAiCompatibleBaseUrl("https://custom-proxy.example.com/v1", "tp-123"),
        )
        assertEquals(
            "https://token-plan-cn.xiaomimimo.com/v1/models?foo=1",
            resolveEndpointUrl("https://api.xiaomimimo.com/v1", "https://api.xiaomimimo.com/v1/models?foo=1", "/models", "ttp-999"),
        )
        assertTrue(MimoEndpoints.isTokenPlanKey("TTP-abc"))
    }

    @Test
    fun mimoOpenAiDisablesThinkingWhenOffAndOmitsWhenAuto() {
        val offBody = mutableMapOf<String, Any?>()
        offBody.applyChatReasoning(sampleRequest(AiProtocol.OPENAI_CHAT_COMPLETIONS, AiReasoningLevel.OFF))
        assertEquals(mapOf("type" to "disabled"), offBody["thinking"])
        assertNull(offBody["reasoning_effort"])

        val autoBody = mutableMapOf<String, Any?>()
        autoBody.applyChatReasoning(sampleRequest(AiProtocol.OPENAI_CHAT_COMPLETIONS, AiReasoningLevel.AUTO))
        assertNull(autoBody["thinking"])
    }

    @Test
    fun mimoAnthropicIncludesBudgetTokensStrictlyBelowMaxTokens() {
        val body = mutableMapOf<String, Any?>("max_tokens" to 2048)
        body.applyAnthropicReasoning(sampleRequest(AiProtocol.ANTHROPIC_MESSAGES, AiReasoningLevel.HIGH))
        @Suppress("UNCHECKED_CAST")
        val thinking = body["thinking"] as Map<String, Any>
        assertEquals("enabled", thinking["type"])
        val budget = thinking["budget_tokens"] as Int
        assertTrue(budget in 1 until 2048)
    }

    private fun sampleRequest(protocol: String, level: AiReasoningLevel) = AiGenerateRequest(
        model = AiModelConfig(
            id = "m1",
            provider = AiProviderConfig(
                id = "xiaomi_mimo",
                name = "Xiaomi MiMo",
                protocol = protocol,
                baseUrl = "https://api.xiaomimimo.com/v1",
                apiKey = "sk-test",
            ),
            displayName = "MiMo",
            modelId = "mimo-v2.6-pro",
        ),
        messages = listOf(AiMessage(AiMessageRole.USER, "hi")),
        params = AiGenerationParams(reasoningLevel = level, temperature = 0.7f),
    )
}
