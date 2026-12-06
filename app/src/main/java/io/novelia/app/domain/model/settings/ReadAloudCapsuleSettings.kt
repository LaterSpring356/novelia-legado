package io.novelia.app.domain.model.settings

import androidx.compose.runtime.Stable

/**
 * 悬浮窗/底栏胶囊的设置面。（上游 db8e715d8a ReadAloudSettings 的胶囊切面）
 */
@Stable
data class ReadAloudCapsuleSettings(
    /** 朗读时显示悬浮窗胶囊（应用不可见且已授权悬浮窗时生效）。 */
    val showReadAloudCapsule: Boolean = true,
    /** 位置是否允许用户拖拽记忆；关闭时锁定默认位置。 */
    val capsuleAutoCollapse: Boolean = true,
    /** 相对屏幕底部中央默认中心的 dp 偏移；应用内外共用，尺寸/系统栏不参与。 */
    val capsuleOffsetX: Float = 0f,
    val capsuleOffsetY: Float = 0f,
)
