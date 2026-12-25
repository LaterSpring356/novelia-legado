package io.novelia.app.data.novelia

import io.novelia.app.constant.BookType
import io.novelia.app.data.entities.Book
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.domain.novelia.NoveliaBookSummary
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaFavoredFolder
import io.novelia.app.domain.novelia.NoveliaShelfGateway
import io.novelia.app.domain.novelia.NoveliaShelfIds
import io.novelia.app.domain.novelia.NoveliaShelfRepository
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.isNotShelf
import io.novelia.app.help.book.removeType
import io.novelia.app.utils.GSON
import io.novelia.app.utils.fromJsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 阅读器退出时“加入书架”的账号收藏目标。
 * 文库阅读实体是分卷，收藏必须落到整部作品的父书。
 */
data class NoveliaReaderShelfTarget(
    val bookUrl: String,
    val origin: String,
    val kind: NoveliaContentKind,
)

fun resolveNoveliaReaderShelfTarget(book: Book): NoveliaReaderShelfTarget? = when (book.origin) {
    NoveliaBookMirror.ORIGIN_WEB -> NoveliaReaderShelfTarget(
        bookUrl = book.bookUrl,
        origin = NoveliaBookMirror.ORIGIN_WEB,
        kind = NoveliaContentKind.Web,
    )
    NoveliaBookMirror.ORIGIN_WENKU -> NoveliaReaderShelfTarget(
        bookUrl = book.bookUrl,
        origin = NoveliaBookMirror.ORIGIN_WENKU,
        kind = NoveliaContentKind.Wenku,
    )
    NoveliaBookMirror.ORIGIN_WENKU_VOLUME -> {
        val variables = NoveliaShelfMerger.variableMapOf(book.variable)
        val parentUrl = variables[NoveliaBookMirror.VAR_PARENT_BOOK_URL]
            ?.takeIf { it.isNotBlank() }
            ?: variables[NoveliaBookMirror.VAR_VOLUME_NOVEL_ID]
                ?.takeIf { it.isNotBlank() }
                ?.let(NoveliaBookMirror::wenkuBookUrl)
            ?: return null
        NoveliaReaderShelfTarget(
            bookUrl = parentUrl,
            origin = NoveliaBookMirror.ORIGIN_WENKU,
            kind = NoveliaContentKind.Wenku,
        )
    }
    else -> null
}

data class NoveliaShelfMergePlan(
    val inserts: List<Book>,
    val updates: List<Book>,
    val deletes: List<Book>,
)

/**
 * Persist an explicitly authorized offline favorite without calling the cloud API.
 * Existing local reading progress and detail-only fields are preserved.
 */
internal suspend fun saveNoveliaOfflineFavorite(
    bookRepository: BookRepository,
    summary: NoveliaBookSummary,
    kind: NoveliaContentKind,
    favoredId: String,
): Book {
    val incoming = NoveliaShelfMerger.toMirrorBook(
        summary.copy(favoredId = favoredId),
        kind,
    )
    val existing = bookRepository.getBook(incoming.bookUrl)
    val merged = existing?.let { NoveliaShelfMerger.overlayShelfOntoLocal(it, incoming) }
        ?: incoming
    val saved = merged.copy(
        variable = NoveliaShelfMerger.withFavoredId(merged.variable, favoredId),
    ).also { it.removeType(BookType.notShelf) }

    if (existing == null) {
        if (saved.order == 0) saved.order = bookRepository.getMinOrder() - 1
        bookRepository.insert(saved)
    } else {
        bookRepository.update(saved)
    }
    return saved
}

object NoveliaShelfMerger {

    fun toMirrorBook(summary: NoveliaBookSummary, kind: NoveliaContentKind): Book {
        val bookUrl = when (kind) {
            NoveliaContentKind.Web -> {
                val (providerId, novelId) = summary.stableId.split(':', limit = 2)
                    .let { it[0] to it.getOrElse(1) { "" } }
                NoveliaBookMirror.webBookUrl(providerId, novelId)
            }
            NoveliaContentKind.Wenku -> {
                val id = summary.stableId.removePrefix("wenku:")
                NoveliaBookMirror.wenkuBookUrl(id)
            }
        }
        val updatedAt = summary.updatedAt ?: 0L
        // 直接写 variable JSON，避免 putVariable → RuleBigDataHelp（依赖 appCtx，纯 JVM 单测不可用）
        val vars = linkedMapOf<String, String>()
        summary.title.takeIf { it.isNotBlank() }?.let {
            vars[NoveliaBookMirror.VAR_TITLE_JP] = it
        }
        summary.titleZh?.takeIf { it.isNotBlank() }?.let {
            vars[NoveliaBookMirror.VAR_TITLE_ZH] = it
        }
        summary.attentions.takeIf { it.isNotEmpty() }?.let {
            vars[NoveliaBookMirror.VAR_ATTENTIONS] = it.joinToString(",")
        }
        summary.status?.takeIf { it.isNotBlank() }?.let {
            vars[NoveliaBookMirror.VAR_STATUS] = it
        }
        summary.favoredId?.takeIf { it.isNotBlank() }?.let {
            vars[NoveliaBookMirror.VAR_FAVORED_ID] = it
        }
        return Book(
            bookUrl = bookUrl,
            tocUrl = bookUrl,
            origin = NoveliaBookMirror.origin(kind),
            originName = NoveliaBookMirror.ORIGIN_NAME,
            name = summary.displayTitle,
            author = summary.authors.joinToString(", "),
            kind = summary.tags.joinToString(",").ifBlank { null },
            coverUrl = summary.cover,
            intro = summary.summary,
            type = BookType.text,
            totalChapterNum = summary.total ?: 0,
            latestChapterTitle = summary.status,
            latestChapterTime = updatedAt,
            lastCheckTime = updatedAt,
            canUpdate = true,
            variable = if (vars.isEmpty()) null else GSON.toJson(vars),
        )
    }

    /**
     * Cloud is source of truth for shelf-visible fields only.
     * Local reading progress and detail-page fields (intro / extra variable) are kept.
     *
     * remote [NoveliaBookSummary.favoredId] 为 null 时保留本地 variable 中的夹 id，
     * 避免 all 列表偶发缺字段把夹归属擦掉。
     */
    fun merge(
        remote: List<NoveliaBookSummary>,
        kind: NoveliaContentKind,
        existingMirrors: List<Book>,
    ): NoveliaShelfMergePlan {
        val remoteBooks = remote.map { toMirrorBook(it, kind) }
        val remoteUrls = remoteBooks.map { it.bookUrl }.toSet()
        val existingByUrl = existingMirrors.associateBy { it.bookUrl }
        val inserts = mutableListOf<Book>()
        val updates = mutableListOf<Book>()
        for (remoteBook in remoteBooks) {
            val local = existingByUrl[remoteBook.bookUrl]
            if (local == null) {
                inserts += remoteBook.copy(lastCheckTime = System.currentTimeMillis())
                continue
            }
            val merged = overlayShelfOntoLocal(local, remoteBook)
            if (isMirrorDirty(local, merged)) {
                updates += merged.copy(lastCheckTime = System.currentTimeMillis())
            }
        }
        val deletes = existingMirrors.filter { 
          !it.isNotShelf && it.bookUrl !in remoteUrls 
        }
        return NoveliaShelfMergePlan(
            inserts = inserts,
            updates = updates,
            deletes = deletes,
        )
    }

    /** Shelf-visible fields only; ignores progress / lastCheckTime / order noise. */
    fun isMirrorDirty(local: Book, incoming: Book): Boolean {
        return local.name != incoming.name ||
            local.author != incoming.author ||
            local.kind != incoming.kind ||
            local.coverUrl != incoming.coverUrl ||
            local.intro != incoming.intro ||
            local.totalChapterNum != incoming.totalChapterNum ||
            local.latestChapterTitle != incoming.latestChapterTitle ||
            local.latestChapterTime != incoming.latestChapterTime ||
            local.origin != incoming.origin ||
            local.originName != incoming.originName ||
            local.tocUrl != incoming.tocUrl ||
            local.variable != incoming.variable
    }

    /**
     * 用书架列表字段盖到本地镜像上，保留详情页写入的 intro / wordCount / 额外 variable。
     */
    fun overlayShelfOntoLocal(local: Book, remote: Book): Book {
        val remoteWithFavored = retainLocalFavoredIdIfRemoteMissing(local, remote)
        val mergedVariable = mergeShelfVariables(local.variable, remoteWithFavored.variable)
        val variable = if (variableMapOf(local.variable) == variableMapOf(mergedVariable)) {
            local.variable
        } else {
            mergedVariable
        }
        return local.copy(
            name = remoteWithFavored.name,
            author = remoteWithFavored.author,
            kind = remoteWithFavored.kind,
            coverUrl = remoteWithFavored.coverUrl,
            intro = local.intro?.takeIf { it.isNotBlank() } ?: remoteWithFavored.intro,
            totalChapterNum = remoteWithFavored.totalChapterNum,
            latestChapterTitle = remoteWithFavored.latestChapterTitle,
            latestChapterTime = remoteWithFavored.latestChapterTime,
            origin = remoteWithFavored.origin,
            originName = remoteWithFavored.originName,
            tocUrl = remoteWithFavored.tocUrl,
            variable = variable,
        )
    }

    fun mergeShelfVariables(local: String?, remote: String?): String? {
        val localMap = variableMapOf(local)
        val remoteMap = variableMapOf(remote)
        if (remoteMap.isEmpty()) return local
        val merged = localMap.toMutableMap()
        for ((key, value) in remoteMap) {
            merged[key] = value
        }
        return GSON.toJson(merged)
    }

    /** remote variable 无 favoredId 时并入 local 的夹 id；remote 有值则以 remote 为准。 */
    fun retainLocalFavoredIdIfRemoteMissing(local: Book, remote: Book): Book {
        if (favoredIdOf(remote) != null) return remote
        val localFavoredId = favoredIdOf(local) ?: return remote
        val map = variableMapOf(remote.variable).toMutableMap()
        map[NoveliaBookMirror.VAR_FAVORED_ID] = localFavoredId
        return remote.copy(variable = GSON.toJson(map))
    }

    fun favoredIdOf(book: Book): String? =
        variableMapOf(book.variable)[NoveliaBookMirror.VAR_FAVORED_ID]?.takeIf { it.isNotBlank() }

    fun variableMapOf(variable: String?): Map<String, String> {
        if (variable.isNullOrBlank()) return emptyMap()
        return runCatching {
            GSON.fromJsonObject<HashMap<String, String>>(variable).getOrNull()
        }.getOrNull().orEmpty()
    }

    fun withFavoredId(variable: String?, favoredId: String): String {
        val map = variableMapOf(variable).toMutableMap()
        map[NoveliaBookMirror.VAR_FAVORED_ID] = favoredId
        return GSON.toJson(map)
    }

    fun withoutFavoredId(variable: String?): String? {
        val map = variableMapOf(variable).toMutableMap()
        if (map.remove(NoveliaBookMirror.VAR_FAVORED_ID) == null) return variable
        if (map.isEmpty()) return null
        return GSON.toJson(map)
    }
}

class NoveliaShelfSync(
    private val shelfRepository: NoveliaShelfRepository,
    private val bookRepository: BookRepository,
    private val folderStore: NoveliaFavoredFolderStore,
) : NoveliaShelfGateway {

    private val syncMutex = Mutex()

    override suspend fun syncFolders() = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val lists = shelfRepository.listFolders()
            folderStore.replaceFolders(lists)
        }
    }

    override suspend fun syncKind(
        kind: NoveliaContentKind,
        force: Boolean,
        pageSize: Int,
    ) = withContext(Dispatchers.IO) {
        // 锁外 fetch（网络 IO 不阻塞写路径）
        if (!folderStore.shouldFetch(kind, force)) return@withContext
        val folders = folderStore.folders(kind)
        val remote = fetchAll(kind, folders, pageSize)
        // 锁内 apply：重读 existing 防止与 putFavorite 覆盖
        syncMutex.withLock {
            applyKindMerge(kind, remote)
            // 夹列表未就绪的 fallback "all" 拉网不落 TTL：all 列表可能缺 favored
            // 字段，fresh insert 无法归夹；不 markSynced 让下次 syncKind 按夹重拉归位
            if (folders.isNotEmpty()) folderStore.markSynced(kind)
        }
    }

    override fun invalidate(kind: NoveliaContentKind) {
        folderStore.invalidate(kind)
    }

    override suspend fun syncAll(pageSize: Int) = withContext(Dispatchers.IO) {
        // 先同步夹列表（fetchAll 需要夹列表做 per-folder 拉网）
        syncMutex.withLock {
            val lists = shelfRepository.listFolders()
            folderStore.replaceFolders(lists)
        }
        // 锁外 fetch per-folder（网络 IO 不阻塞写路径）
        val kinds = listOf(NoveliaContentKind.Web, NoveliaContentKind.Wenku)
        val plans = kinds.map { kind ->
            val folders = folderStore.folders(kind)
            FetchResult(kind, fetchAll(kind, folders, pageSize), folders.isNotEmpty())
        }
        // 锁内 apply：merge + write
        syncMutex.withLock {
            val mergePlans = plans.map { fr ->
                val existing = bookRepository.getBooksByOrigins(listOf(NoveliaBookMirror.origin(fr.kind)))
                val plan = NoveliaShelfMerger.merge(fr.remote, fr.kind, existing)
                Triple(plan.inserts, plan.updates, plan.deletes)
            }
            bookRepository.applyShelfMergePlans(
                plans = mergePlans,
                onBeforeDelete = { book ->
                  WenkuLocalLifecycle.cascadeNovelIdOnParentRemove(book.origin, book.bookUrl)
                    ?.let { WenkuVolumeBooks.deleteByNovelId(it) }
                  BookHelp.clearCache(book)
                },
            )
            plans.forEach { fr ->
                if (fr.hadFolders) folderStore.markSynced(fr.kind)
            }
        }
    }

    override suspend fun addWeb(
        providerId: String,
        novelId: String,
        summary: NoveliaBookSummary,
        favoredId: String,
    ) = withContext(Dispatchers.IO) {
        // 与 syncKind/merge 互斥，避免换夹后被进行中的旧 remote 覆盖
        syncMutex.withLock {
            shelfRepository.addWeb(providerId, novelId, favoredId)
            val book = NoveliaShelfMerger.toMirrorBook(
                summary.copy(favoredId = favoredId),
                NoveliaContentKind.Web,
            ).copy(lastCheckTime = System.currentTimeMillis())
            upsertMirror(book)
            folderStore.invalidate(NoveliaContentKind.Web)
        }
    }

    override suspend fun addWenku(
        novelId: String,
        summary: NoveliaBookSummary,
        favoredId: String,
    ) = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            shelfRepository.addWenku(novelId, favoredId)
            val book = NoveliaShelfMerger.toMirrorBook(
                summary.copy(favoredId = favoredId),
                NoveliaContentKind.Wenku,
            ).copy(lastCheckTime = System.currentTimeMillis())
            upsertMirror(book)
            folderStore.invalidate(NoveliaContentKind.Wenku)
        }
    }

    override suspend fun putFavorite(bookUrl: String, origin: String, favoredId: String) {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                when (origin) {
                    NoveliaBookMirror.ORIGIN_WEB -> {
                        val (providerId, novelId) = NoveliaBookMirror.parseWebBookUrl(bookUrl)
                            ?: error("invalid novelia web bookUrl: $bookUrl")
                        shelfRepository.addWeb(providerId, novelId, favoredId)
                        folderStore.invalidate(NoveliaContentKind.Web)
                    }
                    NoveliaBookMirror.ORIGIN_WENKU -> {
                        val novelId = NoveliaBookMirror.parseWenkuBookUrl(bookUrl)
                            ?: error("invalid novelia wenku bookUrl: $bookUrl")
                        shelfRepository.addWenku(novelId, favoredId)
                        folderStore.invalidate(NoveliaContentKind.Wenku)
                    }
                    else -> error("not a novelia cloud book: $origin")
                }
                // 旁路：写回本地镜像 favoredId（换夹 / 新收藏后列表过滤立即正确）
                bookRepository.getBook(bookUrl)?.let { book ->
                    book.variable = NoveliaShelfMerger.withFavoredId(book.variable, favoredId)
                    bookRepository.update(book)
                }
            }
        }
    }

    override suspend fun deleteFavorite(bookUrl: String, origin: String) {
        withContext(Dispatchers.IO) {
            syncMutex.withLock {
                val favoredId = bookRepository.getBook(bookUrl)
                    ?.let { NoveliaShelfMerger.favoredIdOf(it) }
                    ?: NoveliaShelfIds.DEFAULT_FOLDER
                when (origin) {
                    NoveliaBookMirror.ORIGIN_WEB -> {
                        val (providerId, novelId) = NoveliaBookMirror.parseWebBookUrl(bookUrl)
                            ?: error("invalid novelia web bookUrl: $bookUrl")
                        shelfRepository.removeWeb(providerId, novelId, favoredId)
                        folderStore.invalidate(NoveliaContentKind.Web)
                    }
                    NoveliaBookMirror.ORIGIN_WENKU -> {
                        val novelId = NoveliaBookMirror.parseWenkuBookUrl(bookUrl)
                            ?: error("invalid novelia wenku bookUrl: $bookUrl")
                        shelfRepository.removeWenku(novelId, favoredId)
                        folderStore.invalidate(NoveliaContentKind.Wenku)
                    }
                    else -> error("not a novelia cloud book: $origin")
                }
            }
        }
    }

    override suspend fun removeByBookUrl(bookUrl: String, origin: String) {
        val book = bookRepository.getBook(bookUrl) ?: return
        removeBook(book)
    }

    override suspend fun createFolder(kind: NoveliaContentKind, title: String): String {
        val id = shelfRepository.createFolder(kind, title)
        // 写成功后刷新夹列表；书 TTL 不变
        runCatching { syncFolders() }
        return id
    }

    override suspend fun renameFolder(kind: NoveliaContentKind, id: String, title: String) {
        shelfRepository.renameFolder(kind, id, title)
        runCatching { syncFolders() }
    }

    override suspend fun deleteFolder(kind: NoveliaContentKind, id: String) {
        shelfRepository.deleteFolder(kind, id)
        // 只删夹元数据；孤儿书仍在镜像里，仅「全部」可见 → 刷新夹列表即可
        runCatching { syncFolders() }
    }

    suspend fun removeBook(book: Book) {
        deleteFavorite(book.bookUrl, book.origin)
        if (book.origin == NoveliaBookMirror.ORIGIN_WENKU) {
            val novelId = NoveliaBookMirror.parseWenkuBookUrl(book.bookUrl)
            if (novelId != null) {
                WenkuVolumeBooks.deleteByNovelId(novelId)
            }
        }
        BookHelp.clearCache(book)
        bookRepository.deleteChaptersByBook(book.bookUrl)
        bookRepository.delete(book)
    }

    private data class FetchResult(
        val kind: NoveliaContentKind,
        val remote: List<NoveliaBookSummary>,
        val hadFolders: Boolean,
    )

    /** apply 已 fetch 的 remote 到 DB（锁内调用） */
    private suspend fun applyKindMerge(kind: NoveliaContentKind, remote: List<NoveliaBookSummary>) {
        val origin = NoveliaBookMirror.origin(kind)
        val existing = bookRepository.getBooksByOrigins(listOf(origin))
        val plan = NoveliaShelfMerger.merge(remote, kind, existing)
        bookRepository.applyShelfMergePlans(
            plans = listOf(Triple(plan.inserts, plan.updates, plan.deletes)),
            onBeforeDelete = { BookHelp.clearCache(it) },
        )
    }

    /**
     * B3: 按真实夹分页拉网。遍历当前 kind 的每个夹，对每个夹调
     * favored-{kind}/{favoredId} 分页拉取，合并结果。
     * 若夹列表为空，fallback 到 all 一次拉取（兼容冷启动夹未同步）。
     */
    private suspend fun fetchAll(
        kind: NoveliaContentKind,
        folders: List<NoveliaFavoredFolder>,
        pageSize: Int,
    ): List<NoveliaBookSummary> {
        if (folders.isEmpty()) {
            // 夹列表尚未同步，fallback 到 all
            return fetchAllPages(kind, NoveliaShelfIds.ALL_FOLDERS, pageSize)
        }
        val all = mutableListOf<NoveliaBookSummary>()
        for (folder in folders) {
            all += fetchAllPages(kind, folder.id, pageSize)
        }
        return all
    }

    private suspend fun fetchAllPages(
        kind: NoveliaContentKind,
        favoredId: String,
        pageSize: Int,
    ): List<NoveliaBookSummary> {
        val items = mutableListOf<NoveliaBookSummary>()
        var page = 0
        while (true) {
            val result = when (kind) {
                NoveliaContentKind.Web ->
                    shelfRepository.listWeb(page = page, pageSize = pageSize, query = "", favoredId = favoredId)
                NoveliaContentKind.Wenku ->
                    shelfRepository.listWenku(page = page, pageSize = pageSize, favoredId = favoredId)
            }
            items += if (favoredId == NoveliaShelfIds.ALL_FOLDERS) {
                // 仅 all 列表服务端回填 favored 字段
                result.items
            } else {
                // 逐夹列表服务端不回 favored，但夹 id 已知——本地盖章补上，
                // 否则镜像书缺夹归属键、文件夹子页全部空白
                result.items.map { it.copy(favoredId = favoredId) }
            }
            if (result.items.size < pageSize) break
            page += 1
        }
        return items
    }

    private suspend fun upsertMirror(book: Book) {
        val existing = bookRepository.getBook(book.bookUrl)
        if (existing == null) {
            bookRepository.insert(book)
        } else {
            val merged = NoveliaShelfMerger.overlayShelfOntoLocal(existing, book)
            if (NoveliaShelfMerger.isMirrorDirty(existing, merged)) {
                bookRepository.update(merged.copy(lastCheckTime = System.currentTimeMillis()))
            }
        }
    }
}
