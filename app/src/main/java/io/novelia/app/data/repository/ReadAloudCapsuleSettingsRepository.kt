package io.novelia.app.data.repository

import android.content.Context
import io.novelia.app.data.local.preferences.LocalPreferencesKeys
import io.novelia.app.data.local.preferences.LocalPreferencesRepository
import io.novelia.app.domain.gateway.ReadAloudCapsuleSettingsGateway
import io.novelia.app.domain.model.settings.ReadAloudCapsuleSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * 胶囊设置的 DataStore 实现。（上游 db8e715d8a 的胶囊切面）
 *
 * 键名与上游对齐（capsuleAutoCollapse 沿用上游既有键；偏移量用上游同款
 * read_aloud_capsule_offset_* 键，将来引擎现代化合并设置时无缝）。
 */
class ReadAloudCapsuleSettingsRepository(
    @Suppress("unused") private val context: Context,
    private val localPreferences: LocalPreferencesRepository,
) : ReadAloudCapsuleSettingsGateway {

    private val showReadAloudCapsuleFlow = localPreferences.getPreference(
        LocalPreferencesKeys.SHOW_READ_ALOUD_CAPSULE, true
    )
    private val capsuleAutoCollapseFlow = localPreferences.getPreference(
        LocalPreferencesKeys.CAPSULE_AUTO_COLLAPSE, true
    )
    private val capsuleOffsetXFlow = localPreferences.getPreference(
        LocalPreferencesKeys.CAPSULE_OFFSET_X, 0f
    )
    private val capsuleOffsetYFlow = localPreferences.getPreference(
        LocalPreferencesKeys.CAPSULE_OFFSET_Y, 0f
    )

    override val settings: Flow<ReadAloudCapsuleSettings> = combine(
        showReadAloudCapsuleFlow,
        capsuleAutoCollapseFlow,
        capsuleOffsetXFlow,
        capsuleOffsetYFlow,
    ) { show, autoCollapse, offsetX, offsetY ->
        ReadAloudCapsuleSettings(
            showReadAloudCapsule = show,
            capsuleAutoCollapse = autoCollapse,
            capsuleOffsetX = offsetX,
            capsuleOffsetY = offsetY,
        )
    }.distinctUntilChanged()

    override val currentSettings: ReadAloudCapsuleSettings
        get() = runBlocking { settings.first() }

    override suspend fun update(transform: (ReadAloudCapsuleSettings) -> ReadAloudCapsuleSettings) {
        val next = transform(settings.first())
        localPreferences.updatePreference(
            LocalPreferencesKeys.SHOW_READ_ALOUD_CAPSULE, next.showReadAloudCapsule
        )
        localPreferences.updatePreference(
            LocalPreferencesKeys.CAPSULE_AUTO_COLLAPSE, next.capsuleAutoCollapse
        )
        localPreferences.updatePreference(LocalPreferencesKeys.CAPSULE_OFFSET_X, next.capsuleOffsetX)
        localPreferences.updatePreference(LocalPreferencesKeys.CAPSULE_OFFSET_Y, next.capsuleOffsetY)
    }
}
