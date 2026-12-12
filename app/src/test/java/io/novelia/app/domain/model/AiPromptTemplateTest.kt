// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AiPromptTemplateTest {

    @Test
    fun resolveChatReplacesLegacyPlaceholdersWithDefaultChatPrompt() {
        assertEquals(AiPromptTemplate.DEFAULT_CHAT, AiPromptTemplate.resolveChat(null))
        assertEquals(AiPromptTemplate.DEFAULT_CHAT, AiPromptTemplate.resolveChat("   "))
        assertEquals(AiPromptTemplate.DEFAULT_CHAT, AiPromptTemplate.resolveChat("You are a helpful AI assistant."))
        assertEquals(AiPromptTemplate.DEFAULT_CHAT, AiPromptTemplate.resolveChat("你是一个有帮助的 AI 助手。"))
        assertEquals(AiPromptTemplate.DEFAULT_CHAT, AiPromptTemplate.resolveChat("你是一個有幫助的 AI 助手。"))
    }

    @Test
    fun resolveChatPreservesCustomSystemPrompt() {
        val custom = "Always answer in concise Japanese bullet points."
        assertEquals(custom, AiPromptTemplate.resolveChat(custom))
    }
}
