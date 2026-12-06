package io.novelia.app.data.novelia

import android.content.Context
import io.novelia.app.R
import io.novelia.app.data.entities.Book
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaShelfGateway

const val NOVELIA_FAVORED_FOLDER_LIMIT = 20

/** 删夹时书处理方式 */
enum class DeleteFolderMode {
    /** 仅删夹元数据，书变孤儿在「全部」可见 */
    ONLY,
    /** 删夹并取消该夹所有书的收藏 */
    UNFAVORITE,
    /** 删夹并将书迁移到其他夹 */
    MIGRATE,
}

data class NoveliaFolderBookRef(
    val bookUrl: String,
    val origin: String,
)

data class NoveliaDeleteFolderResult(
    val succeeded: Int,
    val failed: Int,
) {
    val total: Int get() = succeeded + failed
}

class NoveliaFavoredFolderLoginRequired : IllegalStateException("请先登录")
class NoveliaFavoredFolderLimitReached : IllegalStateException("收藏夹数量已达上限（20）")

fun sharedFavoredId(ids: Collection<String?>): String? {
    val present = ids.mapNotNull { it?.takeIf(String::isNotBlank) }.toSet()
    return present.singleOrNull()
}

suspend fun createNoveliaFavoredFolder(
    isLoggedIn: Boolean,
    folderCount: Int,
    title: String,
    create: suspend (String) -> String,
): String {
    if (!isLoggedIn) throw NoveliaFavoredFolderLoginRequired()
    if (folderCount >= NOVELIA_FAVORED_FOLDER_LIMIT) throw NoveliaFavoredFolderLimitReached()
    val name = title.trim()
    require(name.isNotEmpty()) { "folder title is blank" }
    return create(name)
}

suspend fun createNoveliaFavoredFolder(
    isLoggedIn: Boolean,
    folderStore: NoveliaFavoredFolderStore,
    shelfGateway: NoveliaShelfGateway,
    kind: NoveliaContentKind,
    title: String,
): String = createNoveliaFavoredFolder(
    isLoggedIn = isLoggedIn,
    folderCount = folderStore.folders(kind).size,
    title = title,
    create = { name -> shelfGateway.createFolder(kind, name) },
)

suspend fun deleteNoveliaFavoredFolderWithMode(
    mode: DeleteFolderMode,
    targetFolderId: String?,
    books: List<NoveliaFolderBookRef>,
    deleteFolder: suspend () -> Unit,
    unfavorite: suspend (NoveliaFolderBookRef) -> Unit,
    migrate: suspend (NoveliaFolderBookRef, String) -> Unit,
): NoveliaDeleteFolderResult {
    deleteFolder()
    if (books.isEmpty()) return NoveliaDeleteFolderResult(0, 0)
    return when (mode) {
        DeleteFolderMode.ONLY -> NoveliaDeleteFolderResult(0, 0)
        DeleteFolderMode.UNFAVORITE -> processBooks(books, unfavorite)
        DeleteFolderMode.MIGRATE -> {
            val target = targetFolderId
            if (target.isNullOrBlank()) {
                NoveliaDeleteFolderResult(0, books.size)
            } else {
                processBooks(books) { migrate(it, target) }
            }
        }
    }
}

suspend fun deleteNoveliaFavoredFolderWithMode(
    shelfGateway: NoveliaShelfGateway,
    kind: NoveliaContentKind,
    folderId: String,
    mode: DeleteFolderMode,
    targetFolderId: String?,
    books: List<NoveliaFolderBookRef>,
): NoveliaDeleteFolderResult = deleteNoveliaFavoredFolderWithMode(
    mode = mode,
    targetFolderId = targetFolderId,
    books = books,
    deleteFolder = { shelfGateway.deleteFolder(kind, folderId) },
    unfavorite = { shelfGateway.removeByBookUrl(it.bookUrl, it.origin) },
    migrate = { book, target -> shelfGateway.putFavorite(book.bookUrl, book.origin, target) },
)

fun NoveliaDeleteFolderResult.toastMessage(context: Context): String = when {
    total == 0 -> context.getString(R.string.bookshelf_delete_no_books)
    failed > 0 -> context.getString(R.string.bookshelf_delete_partial, failed, total)
    else -> context.getString(R.string.bookshelf_delete_done)
}

fun createNoveliaFavoredFolderErrorMessage(context: Context, error: Throwable): String = when (error) {
    is NoveliaFavoredFolderLoginRequired -> error.message ?: "请先登录"
    is NoveliaFavoredFolderLimitReached -> context.getString(R.string.bookshelf_folder_limit)
    else -> error.localizedMessage ?: "创建失败"
}

suspend fun removeNoveliaFavorites(
    isLoggedIn: Boolean,
    books: List<NoveliaFolderBookRef>,
    unfavorite: suspend (NoveliaFolderBookRef) -> Unit,
): NoveliaDeleteFolderResult {
    if (!isLoggedIn) throw NoveliaFavoredFolderLoginRequired()
    return processBooks(books, unfavorite)
}

private suspend fun processBooks(
    books: List<NoveliaFolderBookRef>,
    action: suspend (NoveliaFolderBookRef) -> Unit,
): NoveliaDeleteFolderResult {
    var ok = 0
    var fail = 0
    for (book in books) {
        try {
            if (NoveliaBookMirror.isCloudOrigin(book.origin)) {
                action(book)
                ok++
            }
        } catch (_: Exception) {
            fail++
        }
    }
    return NoveliaDeleteFolderResult(ok, fail)
}

fun favoredIdOfBooks(
    bookUrls: Set<String>,
    favoredIdOf: (String) -> String?,
): String? = sharedFavoredId(bookUrls.map(favoredIdOf))

fun folderBooksOf(books: List<Book>, folderId: String): List<NoveliaFolderBookRef> =
    books.mapNotNull { book ->
        if (NoveliaShelfMerger.favoredIdOf(book) != folderId) return@mapNotNull null
        NoveliaFolderBookRef(book.bookUrl, book.origin)
    }

suspend fun collectNoveliaFolderBooks(
    bookRepository: BookRepository,
    kind: NoveliaContentKind,
    folderId: String,
): List<NoveliaFolderBookRef> {
    val origin = NoveliaBookMirror.origin(kind)
    return folderBooksOf(bookRepository.getBooksByOrigins(listOf(origin)), folderId)
}