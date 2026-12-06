package io.novelia.app.domain.gateway

import io.novelia.app.domain.model.settings.ReadAloudCapsuleSettings
import kotlinx.coroutines.flow.Flow

/**
 * 悬浮窗/底栏胶囊的设置契约。（上游 db8e715d8a 的 ReadAloudSettingsGateway 胶囊切面）
 *
 * 与上游的差异：上游网关承载整套朗读设置（TTS 引擎/定时/切分等），
 * 本仓引擎仍是旧架构，只把胶囊消费的设置面收进本网关，其余留在 ReadConfig；
 * 引擎现代化时再对齐上游全量模型。
 */
interface ReadAloudCapsuleSettingsGateway {
    val currentSettings: ReadAloudCapsuleSettings
    val settings: Flow<ReadAloudCapsuleSettings>
    suspend fun update(transform: (ReadAloudCapsuleSettings) -> ReadAloudCapsuleSettings)
}
