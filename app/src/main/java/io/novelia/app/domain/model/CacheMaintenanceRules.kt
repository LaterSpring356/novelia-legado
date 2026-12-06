package io.novelia.app.domain.model

/** Pure cache-maintenance rules shared by the repository and focused unit tests. */
object CacheMaintenanceRules {

    const val ChapterContentSuffix = ".nb"
    const val NoveliaTracksSuffix = ".novelia.tracks.json"
    const val BookImageFolderName = "images"

    /**
     * Returns the chapter identity shared by the chapter directory, `.nb` and Novelia tracks files.
     * Empty legal subjects deliberately disable orphan detection for a book with no loaded TOC.
     */
    fun findOrphanSubjects(
        cachedEntryNames: List<String>,
        legalSubjects: Set<String>,
        bookImageFolderName: String = BookImageFolderName,
    ): List<String> {
        if (legalSubjects.isEmpty()) return emptyList()
        return cachedEntryNames.filter { name ->
            if (name == bookImageFolderName) return@filter false
            subjectOfCachedEntry(name) !in legalSubjects
        }
    }

    fun subjectOfCachedEntry(name: String): String = when {
        name.endsWith(NoveliaTracksSuffix) -> name.removeSuffix(NoveliaTracksSuffix)
        name.endsWith(ChapterContentSuffix) -> name.removeSuffix(ChapterContentSuffix)
        else -> name
    }

    fun cacheSubjectOfChapterFileName(fileName: String): String =
        subjectOfCachedEntry(fileName)

    fun parseStoredWordCount(raw: String?): Int? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        wanRegex.matchEntire(value)?.let { match ->
            val wan = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
            return (wan * 10_000).toLong().coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        }
        plainRegex.matchEntire(value)?.let { match ->
            return match.groupValues[1].replace(",", "").toLongOrNull()
                ?.coerceIn(0L, Int.MAX_VALUE.toLong())
                ?.toInt()
        }
        return null
    }

    fun sumWordCounts(values: Iterable<Int>): Int {
        var total = 0L
        for (value in values) {
            total += value.toLong()
            if (total > Int.MAX_VALUE) return Int.MAX_VALUE
        }
        return total.toInt()
    }

    private val wanRegex = Regex("""^([\d,.]+)\s*(?:万|万字|wan(?:\s+(?:characters?|chars?))?)$""", RegexOption.IGNORE_CASE)
    private val plainRegex = Regex("""^([\d,]+)\s*(?:字|characters?|chars?)?$""", RegexOption.IGNORE_CASE)
}
