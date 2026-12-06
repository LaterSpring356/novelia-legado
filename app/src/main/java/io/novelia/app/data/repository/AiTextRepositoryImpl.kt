package io.novelia.app.data.repository

import io.novelia.app.data.repository.ai.AiProviderRegistry
import io.novelia.app.data.repository.ai.AnthropicHandler
import io.novelia.app.data.repository.ai.OpenAiChatHandler
import io.novelia.app.data.repository.ai.OpenAiResponsesHandler
import io.novelia.app.domain.gateway.AiStreamEvent
import io.novelia.app.domain.gateway.AiTextGateway
import io.novelia.app.domain.model.AiAvailableModel
import io.novelia.app.domain.model.AiGenerateRequest
import io.novelia.app.domain.model.AiGenerateResponse
import io.novelia.app.domain.model.AiProviderConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class AiTextRepositoryImpl : AiTextGateway {

    private val registry = AiProviderRegistry(
        handlers = listOf(
            OpenAiChatHandler(),
            OpenAiResponsesHandler(),
            AnthropicHandler()
        )
    )

    override suspend fun generate(request: AiGenerateRequest): Result<AiGenerateResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                registry.handlerFor(request.model.provider.protocol).generate(request)
            }.mapCatching { it.getOrThrow() }
        }

    override fun generateStream(request: AiGenerateRequest): Flow<AiStreamEvent> = flow {
        registry.handlerFor(request.model.provider.protocol).stream(request) { emit(it) }
    }.flowOn(Dispatchers.IO)

    override suspend fun fetchModels(provider: AiProviderConfig): Result<List<AiAvailableModel>> =
        withContext(Dispatchers.IO) {
            runCatching {
                registry.handlerFor(provider.protocol).fetchModels(provider).getOrThrow()
            }
        }
}

