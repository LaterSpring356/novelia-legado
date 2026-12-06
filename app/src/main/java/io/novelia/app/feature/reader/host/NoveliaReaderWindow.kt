package io.novelia.app.feature.reader.host

import io.novelia.app.feature.reader.core.model.ReaderPage
import io.novelia.app.feature.reader.core.model.ReaderPageWindow

/**
 * Compose 阅读器翻页窗口状态机（专项 C2 宿主核心逻辑；纯数据、JVM 可单测）。
 *
 * 把「已分页章节表 + 当前指针」映射成 [io.novelia.app.feature.reader.ReaderCanvasSurface]
 * 需要的 [ReaderPageWindow]，实现翻页 / 跨章 / 邻章未就绪的宿主语义：
 * - 翻页移动指针并返回新窗口；到达全书首 / 末返回 null（canvas 据此不消费该次翻页）。
 * - 跨章边界从前一章末 / 后一章首取邻页；邻章尚未分页时该槽位为 null，
 *   [pendingLoadChapter] 指示需补分页的章，接线层加载后窗口自然补全。
 *
 * 不触 Android 框架：接线时由 ReadBook 进度（durChapterIndex / durPageIndex）驱动构造，
 * 分页批次来自 ReaderChapterPaginator。占位页与进度落盘属接线层职责。
 */
class NoveliaReaderWindow(
    private val pagesByChapter: Map<Int, List<ReaderPage>>,
    /** 可变：目录更新（作者追加章节）后由引擎 refreshChapterCount 同步，否则翻页被钳在旧末章。 */
    var chapterCount: Int,
    var chapterIndex: Int,
    var pageIndex: Int,
) {

    private fun pages(chapter: Int): List<ReaderPage> =
        if (chapter in 0 until chapterCount) pagesByChapter[chapter].orEmpty() else emptyList()

    /** 当前指针页；落在尚未分页的邻章时为 null（见 [pendingLoadChapter]）。 */
    fun current(): ReaderPage? = pages(chapterIndex).getOrNull(pageIndex)

    /** 当前指针落在尚未分页的章时返回该章 index（接线层应触发加载），否则 null。 */
    val pendingLoadChapter: Int?
        get() = chapterIndex.takeIf {
            it in 0 until chapterCount && pages(it).isEmpty()
        }

    /**
     * 组装 canvas 窗口：prev/current/next/nextPlus。
     *
     * 滚动模式可能同时露出后面两章：若下一章只有一页，第三槽必须继续落到再下一章首页，
     * 否则章末短页之后会出现空白（上游 #2547）。nextPlus 仅在 next 已就绪时提供；
     * 纯 JVM 状态机保持可用，预取策略由 ComposeReaderEngine 决定。
     */
    fun window(): ReaderPageWindow {
        val cur = current() ?: return ReaderPageWindow()
        val chapterPages = pages(chapterIndex)
        val previous = chapterPages.getOrNull(pageIndex - 1)
            ?: pages(chapterIndex - 1).lastOrNull().takeIf { pageIndex == 0 }
        val next = chapterPages.getOrNull(pageIndex + 1)
            ?: pages(chapterIndex + 1).firstOrNull().takeIf { pageIndex == chapterPages.size - 1 }
        val nextPlus = when {
            next == null -> null
            pageIndex + 2 < chapterPages.size -> chapterPages[pageIndex + 2]
            pageIndex + 1 < chapterPages.size -> pages(chapterIndex + 1).firstOrNull()
            else -> pages(chapterIndex + 1).getOrNull(1) ?: pages(chapterIndex + 2).firstOrNull()
        }
        return ReaderPageWindow(
            previous = previous,
            current = cur,
            next = next,
            nextPlus = nextPlus,
        )
    }

    fun canTurnNext(): Boolean =
        pageIndex + 1 < pages(chapterIndex).size || chapterIndex + 1 < chapterCount

    fun canTurnPrevious(): Boolean =
        pageIndex > 0 || chapterIndex > 0

    /** 翻到下一页 / 下一章首页；全书末尾返回 null（指针不动）。 */
    fun turnNext(): ReaderPageWindow? {
        if (!canTurnNext()) return null
        if (pageIndex + 1 < pages(chapterIndex).size) {
            pageIndex++
        } else {
            chapterIndex++
            pageIndex = 0
        }
        return window()
    }

    /** 翻到上一页 / 上一章末页；全书开头返回 null（指针不动）。 */
    fun turnPrevious(): ReaderPageWindow? {
        if (!canTurnPrevious()) return null
        if (pageIndex > 0) {
            pageIndex--
        } else {
            chapterIndex--
            pageIndex = (pages(chapterIndex).size - 1).coerceAtLeast(0)
        }
        return window()
    }
}
