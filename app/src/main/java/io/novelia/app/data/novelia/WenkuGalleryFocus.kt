package io.novelia.app.data.novelia

/**
 * 文库详情「分卷画廊」放大态状态机（纯 UI / 开读意图，不触库）。
 *
 * ```
 * 无放大:
 *   tap 封面     -> 放大(V)
 *   tap 底栏阅读 -> 开读(上次|默认)
 *
 * 有放大(V):
 *   tap 同一封面 -> 收起(无放大)
 *   tap 其他封面 -> 放大(其他)
 *   tap 底栏阅读 -> 开读(V)
 *   dismiss      -> 无放大
 * ```
 */
object WenkuGalleryFocus {

    /** 开读目标：显式卷 asin，或续读（上次卷|默认卷，由调用方解析） */
    sealed interface OpenTarget {
        data class Volume(val asin: String) : OpenTarget
        data object Resume : OpenTarget
    }

    data class Result(
        /** 下一放大 asin；null = 无放大 */
        val focusedAsin: String?,
        /** 非空则应进入开读路径（懒建卷 / ensure 云端） */
        val open: OpenTarget? = null,
    )

    sealed interface Event {
        data class TapCover(val asin: String) : Event
        data object ReadBar : Event
        data object Dismiss : Event
    }

    fun reduce(focusedAsin: String?, event: Event): Result {
        val focused = focusedAsin?.takeIf { it.isNotBlank() }
        return when (event) {
            is Event.TapCover -> {
                val asin = event.asin.takeIf { it.isNotBlank() } ?: return Result(focused)
                when {
                    focused == null -> Result(focusedAsin = asin)
                    focused == asin -> Result(focusedAsin = null)
                    else -> Result(focusedAsin = asin)
                }
            }
            Event.ReadBar -> when {
                focused != null -> Result(focusedAsin = focused, open = OpenTarget.Volume(focused))
                else -> Result(focusedAsin = null, open = OpenTarget.Resume)
            }
            Event.Dismiss -> Result(focusedAsin = null)
        }
    }
}
