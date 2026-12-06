package io.novelia.app.utils

import io.novelia.app.R
import splitties.init.appCtx

fun formatReadDuration(millis: Long): String {
    val days = millis / (1000 * 60 * 60 * 24)
    val hours = millis % (1000 * 60 * 60 * 24) / (1000 * 60 * 60)
    val minutes = millis % (1000 * 60 * 60) / (1000 * 60)
    val seconds = millis % (1000 * 60) / 1000
    val parts = buildList {
        if (days > 0) add(durationText(R.string.ui_duration_days, "$days days", days))
        if (hours > 0) add(durationText(R.string.ui_duration_hours, "$hours hours", hours))
        if (minutes > 0) {
            add(durationText(R.string.ui_duration_minutes, "$minutes minutes", minutes))
        }
        if (seconds > 0) {
            add(durationText(R.string.ui_duration_seconds, "$seconds seconds", seconds))
        }
    }
    return parts.ifEmpty {
        listOf(runCatching { appCtx.getString(R.string.ui_duration_zero) }.getOrDefault("0 seconds"))
    }
        .joinToString(" ")
}

private fun durationText(id: Int, fallback: String, value: Long): String =
    runCatching { appCtx.getString(id, value) }.getOrDefault(fallback)

