// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.book

import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.ReadStyleResolver
import io.novelia.app.help.config.ReadStyleResolver.ReadStyleMode
import io.novelia.app.utils.GSON
import io.novelia.app.utils.MD5Utils
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/**
 * 阅读配色指纹快照（上游 936e786d70 行为移植）：
 * 同一次章节解析或图片渲染中的所有页面共用同一份配色指纹，配色变更时可精准触发缓存失效与重排。
 */
internal class ChapterCacheTheme(
    private val config: ReadBookConfig.Config,
    mode: ReadStyleMode,
) : AbstractCoroutineContextElement(Key) {
    private val background = ReadStyleResolver.currentBackground(config, mode)
    private val textColor = when (mode) {
        ReadStyleMode.Day -> config.getTextColor()
        ReadStyleMode.Night -> config.getTextColorNight()
        ReadStyleMode.EInk -> config.getTextColorEInk()
    }

    val fingerprint: String = MD5Utils.md5Encode16(
        "${mode.name}:${background.type}:${textColor.length}:$textColor:${background.value}",
    )

    fun isCurrent(): Boolean = fingerprint == capture().fingerprint

    fun configJson(): String = GSON.toJson(GSON.toJsonTree(config).asJsonObject.apply {
        addProperty("bgStr", background.value)
        addProperty("bgType", background.type)
        addProperty("textColor", textColor)
    })

    fun configMap(): Map<String, Any> = config.toMap() + mapOf(
        "bgStr" to background.value,
        "bgType" to background.type,
        "textColor" to textColor,
    )

    companion object Key : CoroutineContext.Key<ChapterCacheTheme> {
        fun isHttpImage(src: String): Boolean =
            src.startsWith("https://", ignoreCase = true) || src.startsWith("http://", ignoreCase = true)

        fun capture(): ChapterCacheTheme =
            ChapterCacheTheme(ReadBookConfig.durConfig, ReadStyleResolver.currentMode())
    }
}
