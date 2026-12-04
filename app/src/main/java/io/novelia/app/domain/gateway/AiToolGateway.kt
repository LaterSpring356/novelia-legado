package io.novelia.app.domain.gateway

import io.novelia.app.domain.model.AiToolCall
import io.novelia.app.domain.model.AiToolDefinition
import io.novelia.app.domain.model.AiToolResult

interface AiToolGateway {
    fun availableTools(): List<AiToolDefinition>
    fun requiresConfirmation(toolName: String): Boolean
    suspend fun execute(call: AiToolCall): AiToolResult
}

