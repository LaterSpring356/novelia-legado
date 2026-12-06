package io.novelia.app.utils

import android.text.format.DateUtils

fun Long.toTimeAgo(): String = DateUtils.getRelativeTimeSpanString(
    this,
    System.currentTimeMillis(),
    DateUtils.MINUTE_IN_MILLIS,
).toString()
