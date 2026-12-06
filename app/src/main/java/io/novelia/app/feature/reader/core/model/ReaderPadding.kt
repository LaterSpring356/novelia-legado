package io.novelia.app.feature.reader.core.model

/**
 * 阅读视口的内容避让内边距（px）：正文/页眉/页脚相对窗口边缘的内缩量。
 *
 * 上游 `ui/book/read/ReaderViewport.kt` 的同名类型；本分支只移植该类型本身
 * （`ReaderViewport`/`ReaderLayoutController` 未随迁），供
 * [io.novelia.app.ui.book.read.ReaderContentAvoidancePolicy] 产出避让量，并在分页
 * （[io.novelia.app.feature.reader.platform.ReaderChapterPaginator]）、页眉页脚装饰
 * 与消息页三处消费。
 */
data class ReaderPadding(
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
)
