// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.readaloud.cast

data class RegexCastEffect(
    val pattern: Regex,
    val label: String = "",
    val voiceId: String? = null,
    val voiceEffect: String = "",
    val soundEffect: String = "",
    val muteText: Boolean = false,
)

/**
 * 纯函数正则分角色切分器（Cast M2）：
 * 按规则优先级把一段正文切分为旁白 / 专用音色 / 变声器 / 音效片段，
 * 过滤空命中和纯空白块，保证切分结果坐标严格递增且不重叠。
 */
object RegexCastSplitter {

    const val SOUND_SEPARATOR = "|"

    data class Part(
        val start: Int,
        val text: String,
        val voiceId: String?,
        val sound: String,
        val label: String = "",
        val voiceEffect: String = "",
    )

    data class SplitResult(
        val parts: List<Part>,
        val trailingSound: String,
    )

    private data class Hit(
        val start: Int,
        val end: Int,
        val rank: Int,
        val effect: RegexCastEffect,
    )

    fun split(
        base: Int,
        raw: String,
        blanked: String = raw,
        effects: List<RegexCastEffect>,
    ): SplitResult {
        if (raw.isEmpty()) return SplitResult(emptyList(), "")
        if (effects.isEmpty()) return SplitResult(listOf(Part(base, raw, null, "")), "")

        val hits = ArrayList<Hit>()
        effects.forEachIndexed { rank, effect ->
            effect.pattern.findAll(blanked).forEach { match ->
                val from = match.range.first
                val to = match.range.last + 1
                if (to > from && to <= raw.length) {
                    hits += Hit(from, to, rank, effect)
                }
            }
        }
        if (hits.isEmpty()) return SplitResult(listOf(Part(base, raw, null, "")), "")

        hits.sortWith(compareBy<Hit> { it.start }.thenBy { it.rank })
        val accepted = ArrayList<Hit>()
        var cursor = 0
        for (hit in hits) {
            if (hit.start < cursor) continue
            accepted += hit
            cursor = hit.end
        }

        val parts = ArrayList<Part>()
        val pendingSounds = ArrayList<String>()
        var pos = 0

        fun flushPlain(from: Int, to: Int) {
            if (to <= from) return
            val slice = raw.substring(from, to)
            if (slice.isBlank()) return
            val sound = pendingSounds.joinToString(SOUND_SEPARATOR)
            pendingSounds.clear()
            parts += Part(
                start = base + from,
                text = slice,
                voiceId = null,
                sound = sound,
            )
        }

        for (hit in accepted) {
            flushPlain(pos, hit.start)
            val slice = raw.substring(hit.start, hit.end)
            if (hit.effect.muteText) {
                if (hit.effect.soundEffect.isNotBlank()) {
                    pendingSounds += hit.effect.soundEffect
                }
            } else if (slice.isNotBlank()) {
                val allSounds = buildList {
                    addAll(pendingSounds)
                    if (hit.effect.soundEffect.isNotBlank()) add(hit.effect.soundEffect)
                }.joinToString(SOUND_SEPARATOR)
                pendingSounds.clear()
                parts += Part(
                    start = base + hit.start,
                    text = slice,
                    voiceId = hit.effect.voiceId?.takeIf { it.isNotBlank() },
                    sound = allSounds,
                    label = hit.effect.label,
                    voiceEffect = hit.effect.voiceEffect,
                )
            }
            pos = hit.end
        }
        flushPlain(pos, raw.length)

        return SplitResult(
            parts = parts,
            trailingSound = pendingSounds.joinToString(SOUND_SEPARATOR),
        )
    }
}
