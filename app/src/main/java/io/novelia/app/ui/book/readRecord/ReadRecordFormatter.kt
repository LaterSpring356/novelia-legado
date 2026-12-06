package io.novelia.app.ui.book.readRecord

import io.novelia.app.utils.formatReadDuration
import io.novelia.app.utils.StringUtils

object ReadRecordFormatter {
    fun formatWords(words: Long): String =
        StringUtils.wordCountFormat(words.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())

    fun formatDuration(millis: Long): String = formatReadDuration(millis)
}

