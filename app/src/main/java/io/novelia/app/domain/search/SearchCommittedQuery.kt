package io.novelia.app.domain.search

import io.novelia.app.ui.main.novelia.discover.DiscoverSection

enum class SearchEditMode {
    Simple,
    Advanced,
}

enum class SearchTagPolarity {
    Include,
    Exclude,
}

data class SearchTag(
    val src: String,
    val dst: String = "",
    val polarity: SearchTagPolarity = SearchTagPolarity.Include,
) {
    val displayDst: String
        get() = dst.ifBlank { src }
}

data class SearchCommittedQuery(
    val mode: SearchEditMode = SearchEditMode.Simple,
    val keyword: String = "",
    val tags: List<SearchTag> = emptyList(),
    val advancedRaw: String = "",
    val tab: DiscoverSection = DiscoverSection.Web,
) {
    val isEmpty: Boolean
        get() = when (mode) {
            SearchEditMode.Simple -> keyword.isBlank() && tags.isEmpty()
            SearchEditMode.Advanced -> advancedRaw.isBlank()
        }

    val queryFingerprint: String
        get() = buildString {
            append(mode.name)
            append('\u0001')
            append(keyword)
            append('\u0001')
            tags.forEach { tag ->
                append(tag.src)
                append('\u0002')
                append(tag.polarity.name)
                append('\u0001')
            }
            append(advancedRaw)
        }

    val historyFingerprint: String
        get() = "$queryFingerprint\u0001${tab.name}"
}
