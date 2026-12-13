package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.api.NoveliaApiConfig
import io.novelia.app.data.novelia.api.NoveliaHttpClient
import io.novelia.app.data.novelia.api.WebNovelChapterDto
import io.novelia.app.data.novelia.api.WebNovelDetailDto
import io.novelia.app.data.novelia.api.WenkuDetailDto
import io.novelia.app.data.novelia.api.WenkuVolumeDto
import io.novelia.app.data.novelia.api.WenkuVolumeProgressDto
import io.novelia.app.domain.novelia.NoveliaContentRepository
import io.novelia.app.domain.novelia.NoveliaWebNovelDetail
import io.novelia.app.domain.novelia.NoveliaWebTocItem
import io.novelia.app.domain.novelia.NoveliaWenkuDetail
import io.novelia.app.domain.novelia.NoveliaWenkuVolume
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl

class NoveliaContentRepositoryImpl(
    private val httpClient: NoveliaHttpClient,
) : NoveliaContentRepository {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override suspend fun getWebNovelDetail(
        providerId: String,
        novelId: String,
    ): NoveliaWebNovelDetail {
        val response = httpClient.getText(
            path = "novel/$providerId/$novelId",
            allowAnonymousFallback = true,
            retryTransient = true,
        )
        val dto = json.decodeFromString(WebNovelDetailDto.serializer(), response)
        return NoveliaWebNovelDetail(
            titleJp = dto.titleJp.orEmpty(),
            titleZh = dto.titleZh,
            authors = dto.authors.mapNotNull { it.name?.takeIf(String::isNotBlank) },
            introductionJp = dto.introductionJp,
            introductionZh = dto.introductionZh,
            attentions = dto.attentions,
            keywords = dto.keywords,
            type = dto.type,
            points = dto.points,
            totalCharacters = dto.totalCharacters,
            visited = dto.visited,
            syncAt = dto.syncAt,
            jp = dto.jp,
            baidu = dto.baidu,
            youdao = dto.youdao,
            gpt = dto.gpt,
            sakura = dto.sakura,
            toc = dto.toc.map { item ->
                NoveliaWebTocItem(
                    titleJp = item.titleJp,
                    titleZh = item.titleZh,
                    chapterId = item.chapterId,
                    createAt = item.createAt,
                )
            },
        )
    }

    override suspend fun getWebChapterContent(
        providerId: String,
        novelId: String,
        chapterId: String,
    ): String {
        val tracks = getWebChapterTracks(providerId, novelId, chapterId)
        return pickParagraphsFromTracks(tracks).joinToString("\n")
    }

    override suspend fun getWebChapterTracks(
        providerId: String,
        novelId: String,
        chapterId: String,
    ): NoveliaChapterTracks {
        val response = httpClient.getText("novel/$providerId/$novelId/chapter/$chapterId")
        val dto = json.decodeFromString(WebNovelChapterDto.serializer(), response)
        return dto.toTracks()
    }

    override suspend fun getWenkuDetail(novelId: String): NoveliaWenkuDetail {
        val response = httpClient.getText(
            path = "wenku/$novelId",
            allowAnonymousFallback = true,
            retryTransient = true,
        )
        val dto = json.decodeFromString(WenkuDetailDto.serializer(), response)
        // volumeZh 是中文上传文件名列表，不是 progress；译源计数只看 volumeJp
        return NoveliaWenkuDetail(
            title = dto.title.orEmpty(),
            titleZh = dto.titleZh,
            authors = dto.authors,
            artists = dto.artists,
            introduction = dto.introduction,
            cover = dto.cover,
            keywords = dto.keywords,
            publisher = dto.publisher,
            imprint = dto.imprint,
            level = dto.level,
            latestPublishAt = dto.latestPublishAt,
            visited = dto.visited,
            webIds = dto.webIds,
            volumes = assignWenkuVolumes(dto.volumes, dto.volumeJp),
            volumeFiles = dto.volumeJp.mapNotNull { it.volumeId?.takeIf(String::isNotBlank) },
        )
    }

    override suspend fun downloadWenkuVolumeFile(
        novelId: String,
        filename: String,
        destFile: java.io.File,
    ) {
        // path segment 编码：空格 → %20，不要用 form 的 URLEncoder(+)
        val fullUrl = NoveliaApiConfig.FilesBaseUrl.toHttpUrl().newBuilder()
            .addPathSegment("files-wenku")
            .addPathSegment(novelId)
            .addPathSegment(filename)
            .build()
            .toString()
        httpClient.getFile(fullUrl).use { input ->
            java.io.FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        }
    }

    override suspend fun downloadWenkuAssembledFile(
        novelId: String,
        volumeId: String,
        mode: String,
        translationsMode: String,
        translations: List<String>,
        destFile: java.io.File,
    ) {
        require(translations.isNotEmpty()) { "translations must not be empty" }
        // 与 web createFileUrl 文件名约定对齐（仅作 query 提示，服务端主要看 mode/translations）
        val filenameHint = buildString {
            append(mode)
            append('.')
            append(if (translationsMode == "parallel") "B" else "Y")
            translations.forEach { append(it.firstOrNull() ?: 'x') }
            append('.')
            append(volumeId)
        }
        val query = buildList {
            add("mode" to mode)
            add("translationsMode" to translationsMode)
            add("filename" to filenameHint)
            translations.forEach { add("translations" to it) }
        }
        httpClient.getAuthFile("wenku/$novelId/file/$volumeId", query).use { input ->
            java.io.FileOutputStream(destFile).use { output ->
                input.copyTo(output)
            }
        }
    }

    companion object {
        fun pickParagraphs(dto: WebNovelChapterDto): List<String> {
            return pickParagraphsFromTracks(dto.toTracks())
        }

        fun pickParagraphsFromTracks(tracks: NoveliaChapterTracks): List<String> {
            return listOfNotNull(
                tracks.sakura.takeIf { it.isNotEmpty() },
                tracks.gpt.takeIf { it.isNotEmpty() },
                tracks.youdao.takeIf { it.isNotEmpty() },
                tracks.baidu.takeIf { it.isNotEmpty() },
                tracks.jp.takeIf { it.isNotEmpty() },
            ).firstOrNull().orEmpty()
        }

        fun WebNovelChapterDto.toTracks(): NoveliaChapterTracks = NoveliaChapterTracks(
            jp = paragraphs,
            sakura = sakuraParagraphs.orEmpty(),
            gpt = gptParagraphs.orEmpty(),
            youdao = youdaoParagraphs.orEmpty(),
            baidu = baiduParagraphs.orEmpty(),
            titleJp = titleJp,
            titleZh = titleZh,
        )

        private fun bestTranslated(progress: WenkuVolumeProgressDto): Int =
            maxOf(progress.sakura, progress.youdao, progress.gpt, progress.baidu)
                .coerceIn(0, progress.total.coerceAtLeast(0))

        /**
         * 分卷元数据 + EPUB 文件名分配。
         *
         * 关键约束：filename **按 volumeJp 下标对齐**，禁止把同一 volumeId 赋给多卷
         *（旧逻辑用标题前缀匹配 progress，同系列多卷会全部命中第一卷文件）。
         * progress 用于 translated/total 与各引擎计数。
         */
        private fun assignWenkuVolumes(
            volumes: List<WenkuVolumeDto>,
            volumeJp: List<WenkuVolumeProgressDto>,
        ): List<NoveliaWenkuVolume> {
            val volumeFiles = volumeJp.mapNotNull { it.volumeId?.takeIf(String::isNotBlank) }
            val usedFileIndexes = mutableSetOf<Int>()
            return volumes.mapIndexedNotNull { index, volume ->
                val asin = volume.asin?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
                val title = volume.title?.takeIf { it.isNotBlank() } ?: asin
                val progress = matchWenkuVolumeProgress(title, index, volumeJp)
                val best = progress?.let { bestTranslated(it) } ?: 0
                val filename = pickUniqueFilename(index, title, volumeFiles, usedFileIndexes)
                NoveliaWenkuVolume(
                    asin = asin,
                    title = title,
                    // 列表用小图；高清单独保留给预览（勿用 cover 盖掉 coverHires）
                    cover = volume.cover?.takeIf { it.isNotBlank() }
                        ?: volume.coverHires?.takeIf { it.isNotBlank() },
                    coverHires = volume.coverHires?.takeIf { it.isNotBlank() }
                        ?: volume.cover?.takeIf { it.isNotBlank() },
                    publishAt = volume.publishAt,
                    translated = best,
                    total = progress?.total?.coerceAtLeast(0) ?: 0,
                    baidu = progress?.baidu?.coerceAtLeast(0) ?: 0,
                    youdao = progress?.youdao?.coerceAtLeast(0) ?: 0,
                    gpt = progress?.gpt?.coerceAtLeast(0) ?: 0,
                    sakura = progress?.sakura?.coerceAtLeast(0) ?: 0,
                    filename = filename,
                )
            }
        }

        /** 优先 index 对齐；冲突时按卷号匹配未占用的文件；绝不复用已占用 filename。 */
        private fun pickUniqueFilename(
            index: Int,
            volumeTitle: String,
            volumeFiles: List<String>,
            usedFileIndexes: MutableSet<Int>,
        ): String? {
            if (volumeFiles.isEmpty()) return null
            if (index in volumeFiles.indices && index !in usedFileIndexes) {
                usedFileIndexes += index
                return volumeFiles[index]
            }
            val volumeNo = extractVolumeNo(volumeTitle)
            if (volumeNo != null) {
                val matched = volumeFiles.indices.firstOrNull { i ->
                    i !in usedFileIndexes &&
                        Regex("""(?:^|[^\d])$volumeNo(?:[^\d]|$)""")
                            .containsMatchIn(volumeFiles[i])
                }
                if (matched != null) {
                    usedFileIndexes += matched
                    return volumeFiles[matched]
                }
            }
            val fallback = volumeFiles.indices.firstOrNull { it !in usedFileIndexes } ?: return null
            usedFileIndexes += fallback
            return volumeFiles[fallback]
        }

        private fun extractVolumeNo(volumeTitle: String): Int? =
            Regex("""(?:^|[^\d])(\d{1,2})(?:[^\d]|$)""")
                .findAll(volumeTitle)
                .mapNotNull { it.groupValues.getOrNull(1)?.toIntOrNull() }
                .lastOrNull() // 取最后一个数字更像卷号（避免标题里年份抢先）

        private fun matchWenkuVolumeProgress(
            volumeTitle: String,
            index: Int,
            pool: List<WenkuVolumeProgressDto>,
        ): WenkuVolumeProgressDto? {
            if (pool.isEmpty()) return null
            val volumeNo = extractVolumeNo(volumeTitle)
            if (volumeNo != null) {
                pool.firstOrNull { item ->
                    val id = item.volumeId.orEmpty()
                    Regex("""(?:^|[^\d])$volumeNo(?:[^\d]|$)""").containsMatchIn(id)
                }?.let { return it }
            }
            return pool.getOrNull(index)
        }
    }
}

