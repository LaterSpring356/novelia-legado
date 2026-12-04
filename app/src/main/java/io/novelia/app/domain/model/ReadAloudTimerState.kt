package io.novelia.app.domain.model

/** Runtime remainder, deliberately separate from the persisted timer preset. */
data class ReadAloudTimerState(
    val minutes: Int = 0,
    val chapters: Int = 0,
    val finishChapterIndex: Int? = null,
)
