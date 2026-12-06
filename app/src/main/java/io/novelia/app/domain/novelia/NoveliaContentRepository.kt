package io.novelia.app.domain.novelia

data class NoveliaWebNovelDetail(
    val titleJp: String,
    val titleZh: String? = null,
    val authors: List<String> = emptyList(),
    val introductionJp: String? = null,
    val introductionZh: String? = null,
    val attentions: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val type: String? = null,
    val points: Int? = null,
    val totalCharacters: Int? = null,
    val visited: Int? = null,
    val syncAt: Long? = null,
    val jp: Int = 0,
    val baidu: Int = 0,
    val youdao: Int = 0,
    val gpt: Int = 0,
    val sakura: Int = 0,
    val toc: List<NoveliaWebTocItem> = emptyList(),
) {
    val displayTitle: String
        get() = titleZh?.takeIf { it.isNotBlank() } ?: titleJp

    val displayIntro: String?
        get() = introductionZh?.takeIf { it.isNotBlank() } ?: introductionJp
}

data class NoveliaWebTocItem(
    val titleJp: String? = null,
    val titleZh: String? = null,
    val chapterId: String? = null,
    val createAt: Long? = null,
) {
    val displayTitle: String
        get() = titleZh?.takeIf { it.isNotBlank() } ?: titleJp.orEmpty()

    val isVolume: Boolean
        get() = chapterId.isNullOrBlank()
}

data class NoveliaWenkuDetail(
    val title: String,
    val titleZh: String? = null,
    val authors: List<String> = emptyList(),
    val artists: List<String> = emptyList(),
    val introduction: String? = null,
    val cover: String? = null,
    val keywords: List<String> = emptyList(),
    val publisher: String? = null,
    val imprint: String? = null,
    val level: String? = null,
    val latestPublishAt: Long? = null,
    val visited: Int? = null,
    val webIds: List<String> = emptyList(),
    val volumes: List<NoveliaWenkuVolume> = emptyList(),
    val volumeFiles: List<String> = emptyList(),
) {
    val displayTitle: String
        get() = titleZh?.takeIf { it.isNotBlank() } ?: title
}

data class NoveliaWenkuVolume(
    val asin: String,
    val title: String,
    /** 列表缩略图 */
    val cover: String? = null,
    /** 预览/保存用高清；缺省时回退 cover */
    val coverHires: String? = null,
    val publishAt: Long? = null,
    val translated: Int = 0,
    val total: Int = 0,
    val baidu: Int = 0,
    val youdao: Int = 0,
    val gpt: Int = 0,
    val sakura: Int = 0,
    /** 对应 volumeJp 的 epub 文件名；可能为空（仅元数据卷） */
    val filename: String? = null,
)

interface NoveliaContentRepository {
    suspend fun getWebNovelDetail(providerId: String, novelId: String): NoveliaWebNovelDetail

    suspend fun getWebChapterContent(
        providerId: String,
        novelId: String,
        chapterId: String,
    ): String

    suspend fun getWebChapterTracks(
        providerId: String,
        novelId: String,
        chapterId: String,
    ): io.novelia.app.data.novelia.NoveliaChapterTracks

    suspend fun getWenkuDetail(novelId: String): NoveliaWenkuDetail

    suspend fun downloadWenkuVolumeFile(novelId: String, filename: String, destFile: java.io.File)

    /**
     * 服务端按 mode/译源组装后的文库卷文件（302 → files-temp）。
     * [mode]: zh | zh-jp | jp-zh（不含 jp）
     * [translationsMode]: priority | parallel
     */
    suspend fun downloadWenkuAssembledFile(
        novelId: String,
        volumeId: String,
        mode: String,
        translationsMode: String,
        translations: List<String>,
        destFile: java.io.File,
    )
}

