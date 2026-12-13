package io.novelia.app.data.repository.ai

import androidx.annotation.Keep
import io.novelia.app.domain.gateway.AiStreamEvent
import io.novelia.app.domain.model.AiAvailableModel
import io.novelia.app.domain.model.AiCapability
import io.novelia.app.domain.model.AiGenerateRequest
import io.novelia.app.domain.model.AiGenerateResponse
import io.novelia.app.domain.model.AiMessage
import io.novelia.app.domain.model.AiMessageRole
import io.novelia.app.domain.model.AiProtocol
import io.novelia.app.domain.model.AiProviderConfig
import io.novelia.app.domain.model.AiReasoningLevel
import io.novelia.app.domain.model.AiToolCall
import io.novelia.app.domain.model.AiToolDefinition
import io.novelia.app.help.MimoEndpoints
import io.novelia.app.help.http.addHeaders
import io.novelia.app.help.http.await
import io.novelia.app.help.http.newCallResponse
import io.novelia.app.help.http.newCallStrResponse
import io.novelia.app.help.http.okHttpClient
import io.novelia.app.help.http.postJson
import io.novelia.app.utils.GSON
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Response

class OpenAiChatHandler : AiProtocolHandler {

    override val protocols = setOf(AiProtocol.OPENAI_CHAT_COMPLETIONS)

    override suspend fun generate(request: AiGenerateRequest): Result<AiGenerateResponse> =
        withContext(Dispatchers.IO) {
            runCatching { generateInternal(request) }
        }

    override suspend fun stream(
        request: AiGenerateRequest,
        emitEvent: suspend (AiStreamEvent) -> Unit
    ) {
        streamInternal(request, emitEvent)
    }

    override suspend fun fetchModels(provider: AiProviderConfig): Result<List<AiAvailableModel>> =
        withContext(Dispatchers.IO) {
            runCatching { fetchModelsInternal(provider) }
        }

    private suspend fun generateInternal(request: AiGenerateRequest): AiGenerateResponse {
        val provider = request.model.provider
        require(provider.baseUrl.isNotBlank() && provider.apiKey.isNotBlank() && request.model.modelId.isNotBlank()) {
            "OpenAI-compatible configuration incomplete: baseUrl, apiKey, and model are required"
        }
        val keyRotator = KeyRotator(provider.apiKey)
        val params = request.params
        val body = mutableMapOf<String, Any?>(
            "model" to request.model.modelId,
            "messages" to request.messages.toOpenAiChatMessages()
        )
        request.tools.takeIf { it.isNotEmpty() }?.let { body["tools"] = it.toOpenAiChatTools() }
        params.temperature?.let { body["temperature"] = it }
        params.maxOutputTokens?.let { body["max_tokens"] = it }
        params.topP?.let { body["top_p"] = it }
        body.applyChatReasoning(request)

        return retryWithBackoff(maxAttempts = 3, keyRotator = keyRotator) {
            val activeKey = keyRotator.currentKey
            val effectiveBaseUrl = resolveOpenAiCompatibleBaseUrl(provider.baseUrl, activeKey)
            val chatUrl = resolveEndpointUrl(effectiveBaseUrl, provider.chatPath, "/chat/completions", activeKey)
            val response = okHttpClient.newCallStrResponse {
                url(chatUrl)
                postJson(GSON.toJson(body))
                addHeaders(
                    provider.headers + provider.customHeaders + mapOf(
                        "Authorization" to "Bearer $activeKey",
                        "Content-Type" to "application/json"
                    )
                )
            }
            if (!response.isSuccessful()) {
                throw Exception("HTTP ${response.code()}: ${response.message()}")
            }
            val json = GSON.fromJson(response.body, OpenAiChatResponse::class.java)
            val text = json?.choices?.firstOrNull()?.message?.content
            if (text.isNullOrBlank()) {
                throw Exception("Empty AI response")
            } else {
                AiGenerateResponse(text = text, rawBody = response.body)
            }
        }
    }

    private suspend fun streamInternal(
        request: AiGenerateRequest,
        emitEvent: suspend (AiStreamEvent) -> Unit
    ) {
        val provider = request.model.provider
        require(provider.baseUrl.isNotBlank() && provider.apiKey.isNotBlank() && request.model.modelId.isNotBlank()) {
            "OpenAI-compatible configuration incomplete: baseUrl, apiKey, and model are required"
        }
        val keyRotator = KeyRotator(provider.apiKey)
        val params = request.params
        val body = mutableMapOf<String, Any?>(
            "model" to request.model.modelId,
            "messages" to request.messages.toOpenAiChatMessages(),
            "stream" to true
        )
        request.tools.takeIf { it.isNotEmpty() }?.let { body["tools"] = it.toOpenAiChatTools() }
        params.temperature?.let { body["temperature"] = it }
        params.maxOutputTokens?.let { body["max_tokens"] = it }
        params.topP?.let { body["top_p"] = it }
        body.applyChatReasoning(request)

        // For streaming, we retry before establishing the SSE connection.
        // Once streaming starts, errors are not retried (partial output would be confusing).
        val response = retryWithBackoff(maxAttempts = 3, keyRotator = keyRotator) {
            val activeKey = keyRotator.currentKey
            val effectiveBaseUrl = resolveOpenAiCompatibleBaseUrl(provider.baseUrl, activeKey)
            val chatUrl = resolveEndpointUrl(effectiveBaseUrl, provider.chatPath, "/chat/completions", activeKey)
            okHttpClient.newCallResponse {
                url(chatUrl)
                postJson(GSON.toJson(body))
                addHeaders(
                    provider.headers + provider.customHeaders + mapOf(
                        "Authorization" to "Bearer $activeKey",
                        "Content-Type" to "application/json"
                    )
                )
            }.also {
                if (!it.isSuccessful) {
                    throw Exception("HTTP ${it.code}: ${it.message}")
                }
            }
        }
        try {
            response.readSseData { data ->
                val root = data.toJsonObject()
                root?.extractApiErrorMessage()?.let { throw Exception(it) }
                runCatching {
                    val chunk = GSON.fromJson(data, OpenAiChatStreamChunk::class.java)
                    val delta = chunk?.choices?.firstOrNull()?.delta
                    val reasoning = delta?.reasoning_content ?: delta?.reasoning
                    if (!reasoning.isNullOrEmpty()) {
                        emitEvent(AiStreamEvent.Reasoning(reasoning))
                    }
                    val content = delta?.content
                    if (!content.isNullOrEmpty()) {
                        emitEvent(AiStreamEvent.Content(content))
                    }
                    delta?.tool_calls?.forEach { toolCall ->
                        emitEvent(
                            AiStreamEvent.ToolCallDelta(
                                id = toolCall.id,
                                index = toolCall.index,
                                name = toolCall.function?.name,
                                argumentsDelta = toolCall.function?.arguments,
                                rawType = toolCall.type ?: "tool_call"
                            )
                        )
                    }
                }.getOrElse {
                    throw Exception("Invalid OpenAI chat stream chunk", it)
                }
            }
        } finally {
            response.close()
        }
    }

    private suspend fun fetchModelsInternal(provider: AiProviderConfig): List<AiAvailableModel> {
        require(provider.baseUrl.isNotBlank() && provider.apiKey.isNotBlank()) {
            "AI provider configuration incomplete: baseUrl and apiKey are required"
        }
        val keyRotator = KeyRotator(provider.apiKey)
        return retryWithBackoff(maxAttempts = 2, keyRotator = keyRotator) {
            val activeKey = keyRotator.currentKey
            val effectiveBaseUrl = resolveOpenAiCompatibleBaseUrl(provider.baseUrl, activeKey)
            val modelsUrl = provider.modelsPath?.let {
                resolveEndpointUrl(effectiveBaseUrl, it, "/models", activeKey)
            } ?: provider.modelsUrl?.let { resolveOpenAiCompatibleModelsUrl(it, activeKey) }
                ?: (effectiveBaseUrl + "/models")
            val response = okHttpClient.newCallStrResponse {
                url(modelsUrl)
                addHeaders(
                    provider.headers + provider.customHeaders + mapOf(
                        "Authorization" to "Bearer $activeKey",
                        "Content-Type" to "application/json"
                    )
                )
            }
            if (!response.isSuccessful()) {
                throw Exception("HTTP ${response.code()}: ${response.message()}")
            }
            val json = GSON.fromJson(response.body, OpenAiModelsResponse::class.java)
            json?.data.toAvailableModels()
        }
    }
}

// ---- Endpoint routing helpers ----

internal fun normalizeEndpointPath(path: String, fallback: String): String {
    val trimmed = path.trim()
    if (trimmed.isEmpty()) return fallback
    if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        return trimmed
    }
    return if (trimmed.startsWith("/")) trimmed else "/$trimmed"
}

internal fun resolveEndpointUrl(
    baseUrl: String,
    endpointPath: String,
    fallbackPath: String,
    apiKey: String,
): String {
    val normalized = normalizeEndpointPath(endpointPath, fallbackPath)
    if (normalized.startsWith("http://", ignoreCase = true) ||
        normalized.startsWith("https://", ignoreCase = true)
    ) {
        val cleaned = if ('?' in normalized) normalized else normalized.trimEnd('/')
        return MimoEndpoints.rewriteOfficialUrlIfMismatched(cleaned, apiKey)
    }
    return baseUrl + normalized
}

internal fun resolveOpenAiCompatibleBaseUrl(baseUrl: String, apiKey: String): String {
    val normalized = MimoEndpoints.normalizeBaseUrl(baseUrl, "/chat/completions")
    return MimoEndpoints.rewriteOfficialUrlIfMismatched(
        url = normalized,
        apiKey = apiKey,
        defaultPathIfMissing = "/v1",
    )
}

internal fun resolveOpenAiCompatibleModelsUrl(modelsUrl: String, apiKey: String): String {
    val trimmed = modelsUrl.trim()
    val normalized = if ('?' in trimmed) trimmed else trimmed.trimEnd('/')
    return MimoEndpoints.rewriteOfficialUrlIfMismatched(
        url = normalized,
        apiKey = apiKey,
        defaultPathIfMissing = "/v1/models",
    )
}

// ---- Message & tool format converters ----

internal fun List<AiMessage>.toOpenAiChatMessages(): List<Map<String, Any?>> {
    return mapNotNull { message ->
        when {
            message.role == AiMessageRole.TOOL -> mapOf(
                "role" to "tool",
                "tool_call_id" to message.toolCallId,
                "content" to message.content
            )
            message.toolCalls.isNotEmpty() -> {
                buildMap {
                    put("role", "assistant")
                    put("content", message.content.takeIf { it.isNotBlank() })
                    put(
                        "tool_calls",
                        message.toolCalls.map {
                            mapOf(
                                "id" to it.id,
                                "type" to "function",
                                "function" to mapOf(
                                    "name" to it.name,
                                    "arguments" to it.arguments
                                )
                            )
                        }
                    )
                }
            }
            else -> mapOf("role" to message.role, "content" to message.content)
        }
    }
}

internal fun List<AiToolDefinition>.toOpenAiChatTools(): List<Map<String, Any?>> {
    return map {
        mapOf(
            "type" to "function",
            "function" to mapOf(
                "name" to it.name,
                "description" to it.description,
                "parameters" to it.inputSchema
            )
        )
    }
}

private fun List<OpenAiModelItem>?.toAvailableModels(): List<AiAvailableModel> {
    return orEmpty()
        .mapNotNull { item ->
            val id = item.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            AiAvailableModel(
                id = id,
                name = item.display_name?.takeIf { it.isNotBlank() }
                    ?: item.displayName?.takeIf { it.isNotBlank() }
                    ?: item.name?.takeIf { it.isNotBlank() }
                    ?: id,
                contextWindow = item.context_window ?: item.contextWindow ?: 0,
                maxOutputTokens = item.max_tokens
                    ?: item.maxTokens
                    ?: item.max_output_tokens
                    ?: item.maxOutputTokens
                    ?: 0
            )
        }
        .distinctBy { it.id }
        .sortedBy { it.name.lowercase() }
}

// ---- Data classes ----

@Keep
internal data class OpenAiChatResponse(
    val choices: List<OpenAiChatChoice>?
)

@Keep
internal data class OpenAiChatChoice(
    val message: OpenAiChatMessage?
)

@Keep
internal data class OpenAiChatMessage(
    val content: String?
)

@Keep
internal data class OpenAiModelsResponse(
    val data: List<OpenAiModelItem>?
)

@Keep
internal data class OpenAiModelItem(
    val id: String?,
    val name: String?,
    val display_name: String?,
    val displayName: String?,
    val context_window: Int?,
    val contextWindow: Int?,
    val max_tokens: Int?,
    val maxTokens: Int?,
    val max_output_tokens: Int?,
    val maxOutputTokens: Int?
)

@Keep
internal data class OpenAiChatStreamChunk(
    val choices: List<OpenAiChatStreamChoice>?
)

@Keep
internal data class OpenAiChatStreamChoice(
    val delta: OpenAiChatStreamDelta?
)

@Keep
internal data class OpenAiChatStreamDelta(
    val content: String?,
    val reasoning_content: String?,
    val reasoning: String?,
    val tool_calls: List<OpenAiChatToolCall>?
)

@Keep
internal data class OpenAiChatToolCall(
    val index: Int?,
    val id: String?,
    val type: String?,
    val function: OpenAiChatToolCallFunction?
)

@Keep
internal data class OpenAiChatToolCallFunction(
    val name: String?,
    val arguments: String?
)

