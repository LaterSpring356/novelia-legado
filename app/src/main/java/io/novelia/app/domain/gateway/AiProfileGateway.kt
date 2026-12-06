package io.novelia.app.domain.gateway

import io.novelia.app.data.entities.AiModelProfile
import io.novelia.app.data.entities.AiProviderProfile
import io.novelia.app.data.entities.AiTaskPreset
import io.novelia.app.domain.model.AiAvailableModel
import io.novelia.app.domain.model.AiModelDraft
import io.novelia.app.domain.model.AiProfileDraft
import io.novelia.app.domain.model.AiProviderDraft
import io.novelia.app.domain.model.AiTaskPresetConfig
import kotlinx.coroutines.flow.Flow

interface AiProfileGateway {
    fun observeProviders(): Flow<List<AiProviderProfile>>
    fun observeModels(): Flow<List<AiModelProfile>>
    fun observePresets(): Flow<List<AiTaskPreset>>
    suspend fun getProvider(id: String): AiProviderProfile?
    suspend fun getModel(id: String): AiModelProfile?
    suspend fun getTaskPreset(taskType: String): AiTaskPresetConfig?
    suspend fun getProviderApiKey(providerId: String): String
    suspend fun saveProvider(draft: AiProviderDraft): AiProviderProfile
    suspend fun saveModel(draft: AiModelDraft): AiModelProfile
    suspend fun importProviderModels(providerId: String, models: List<AiAvailableModel>): List<AiModelProfile>
    suspend fun setDefaultModel(modelProfileId: String): AiTaskPresetConfig
    suspend fun saveDefaultChatProfile(draft: AiProfileDraft): AiTaskPresetConfig
}

