package io.novelia.app.ui.book.search

object NoveliaProviders {
    val ALL: List<Pair<String, String>> = listOf(
        "kakuyomu" to "Kakuyomu",
        "syosetu" to "小説家になろう",
        "novelup" to "Novelup",
        "hameln" to "ハーメルン",
        "pixiv" to "Pixiv",
        "alphapolis" to "アルファポリス",
    )
    val DEFAULT_SELECTED: Set<String> = ALL.map { it.first }.toSet()
}
