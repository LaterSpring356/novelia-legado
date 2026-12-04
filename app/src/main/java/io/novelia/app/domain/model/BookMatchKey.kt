package io.novelia.app.domain.model

import java.text.Normalizer

/**
 * 「是否算同一部作品」的比对键（上游 be4c339caf）。
 *
 * 加入书架查重、阅读记录归属确认都依赖这个判断，必须共用同一份实现：如果一边按规范化比较、
 * 另一边按原始字符串比较，就会出现「查重说有两本、归属确认却以为只有一本」这种自相矛盾的结论。
 *
 * 规则：先做 NFKC（不同书源经常给出全角/半角混排的书名），再折叠连续空白与首尾空白。
 * 上游沿 ReadRecordIdentity 折叠空白；我们 fork 的阅读聚合键尚未引入该规范化，
 * 这里保持自包含，后续统一阅读聚合键时收敛到一处。
 */
object BookMatchKey {

    fun of(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC)
            .trim()
            .replace(Regex("\\s+"), " ")

    /** 任一方作者为空时视为可能同一部作品（旧记录的作者常缺失）。 */
    fun authorCompatible(left: String, right: String): Boolean =
        left.isBlank() || right.isBlank() || left == right
}
