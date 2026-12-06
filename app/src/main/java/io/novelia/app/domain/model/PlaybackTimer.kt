package io.novelia.app.domain.model

object PlaybackTimer {

    const val MIN_MINUTES = 0
    const val MAX_MINUTES = 180
    const val MAX_CHAPTERS = 50
    private const val INCREMENT_MINUTES = 10

    fun normalize(minutes: Int): Int = minutes.coerceIn(MIN_MINUTES, MAX_MINUTES)

    fun normalizeChapters(chapters: Int): Int = chapters.coerceIn(0, MAX_CHAPTERS)

    fun addIncrement(minutes: Int): Int {
        val normalized = normalize(minutes)
        return if (normalized == MAX_MINUTES) {
            MIN_MINUTES
        } else {
            (normalized + INCREMENT_MINUTES).coerceAtMost(MAX_MINUTES)
        }
    }
}
