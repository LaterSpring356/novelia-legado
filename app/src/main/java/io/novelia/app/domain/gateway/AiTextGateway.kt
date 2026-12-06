package io.novelia.app.domain.gateway

import io.novelia.app.domain.model.AiGenerateRequest
import io.novelia.app.domain.model.AiGenerateResponse
import io.novelia.app.domain.model.AiAvailableModel
import io.novelia.app.domain.model.AiProviderConfig
import kotlinx.coroutines.flow.Flow

sealed interface AiStreamEvent {
    data class Content(val text: String) : AiStreamEvent
    data class Reasoning(val text: String) : AiStreamEvent
    data class ToolCallDelta(
        val id: String?,
        val index: Int?,
        val name: String?,
        val argumentsDelta: String?,
        val rawType: String
    ) : AiStreamEvent
}

interface AiTextGateway {
    suspend fun generate(request: AiGenerateRequest): Result<AiGenerateResponse>
    fun generateStream(request: AiGenerateRequest): Flow<AiStreamEvent>
    suspend fun fetchModels(provider: AiProviderConfig): Result<List<AiAvailableModel>>
}

