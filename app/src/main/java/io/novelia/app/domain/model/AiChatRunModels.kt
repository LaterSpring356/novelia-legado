// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.domain.model

data class AiChatPromptMessage(
    val role: String,
    val content: String,
    val parts: List<AiMessagePart>,
    val createdAt: Long
)

data class AiChatRunSnapshot(
    val runId: String,
    val conversationId: String,
    val assistantMessageId: String,
    val state: AiChatRunState,
    val parts: List<AiMessagePart>,
    val thinkingDuration: Int,
    val startedAt: Long
)

sealed interface AiChatRunState {
    data object Running : AiChatRunState

    data class AwaitingToolConfirmation(
        val title: String,
        val description: String
    ) : AiChatRunState
}

data class AiChatRunNotice(
    val id: String,
    val conversationId: String,
    val message: String
)
