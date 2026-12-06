package io.novelia.app.ui.book.info.edit

import android.app.Application
import android.database.sqlite.SQLiteConstraintException
import android.net.Uri
import androidx.lifecycle.viewModelScope
import io.novelia.app.base.BaseViewModel
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.BookType
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.addType
import io.novelia.app.help.book.isAudio
import io.novelia.app.help.book.isImage
import io.novelia.app.help.book.isLocal
import io.novelia.app.help.book.removeType
import io.novelia.app.model.ReadBook
import io.novelia.app.utils.FileUtils
import io.novelia.app.utils.MD5Utils
import io.novelia.app.utils.externalFiles
import io.novelia.app.utils.inputStream
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

class BookInfoEditViewModel internal constructor(
    application: Application,
    private val bookStore: BookInfoEditBookStore,
    private val ioDispatcher: CoroutineDispatcher,
    private val updateCacheFolder: (Book, Book) -> Unit,
) : BaseViewModel(application) {

    constructor(application: Application) : this(
        application,
        AppDbBookInfoEditBookStore,
        Dispatchers.IO,
        { oldBook, newBook -> BookHelp.updateCacheFolder(oldBook, newBook) },
    )

    private var book: Book? = null

    private val _uiState = MutableStateFlow(BookInfoEditUiState())
    val uiState = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<BookInfoEditEffect>(extraBufferCapacity = 16)
    val effects = _effects.asSharedFlow()

    fun onIntent(intent: BookInfoEditIntent) {
        when (intent) {
            is BookInfoEditIntent.LoadBook -> loadBook(intent.bookUrl)
            is BookInfoEditIntent.UpdateName -> _uiState.update { it.copy(name = intent.name) }
            is BookInfoEditIntent.UpdateAuthor -> _uiState.update { it.copy(author = intent.author) }
            is BookInfoEditIntent.UpdateCoverUrl -> _uiState.update { it.copy(coverUrl = intent.coverUrl) }
            is BookInfoEditIntent.UpdateIntro -> _uiState.update { it.copy(intro = intent.intro) }
            is BookInfoEditIntent.UpdateRemark -> _uiState.update { it.copy(remark = intent.remark) }
            is BookInfoEditIntent.UpdateKinds -> _uiState.update { it.copy(kindList = intent.kinds) }
            BookInfoEditIntent.ResetKinds -> resetKinds()
            is BookInfoEditIntent.UpdateBookType -> {
                _uiState.update { it.copy(selectedType = intent.bookType) }
            }
            is BookInfoEditIntent.UpdateFixedType -> {
                _uiState.update { it.copy(fixedType = intent.fixed) }
            }
            BookInfoEditIntent.ResetCover -> resetCover()
            BookInfoEditIntent.OpenChangeCoverSources -> {
                val state = _uiState.value
                _effects.tryEmit(
                    BookInfoEditEffect.OpenChangeCoverSources(state.name, state.author),
                )
            }
            BookInfoEditIntent.SelectCoverImage -> {
                _effects.tryEmit(BookInfoEditEffect.SelectCoverImage)
            }
            is BookInfoEditIntent.CoverImageSelected -> saveCoverImage(intent.uri)
            BookInfoEditIntent.Save -> save()
            BookInfoEditIntent.Cancel -> _effects.tryEmit(BookInfoEditEffect.NavigateBack)
        }
    }

    private fun loadBook(bookUrl: String) {
        viewModelScope.launch(ioDispatcher) {
            val loadedBook = bookStore.loadBook(bookUrl) ?: return@launch
            book = loadedBook
            val selectedType = when {
                loadedBook.isImage -> BookInfoEditType.IMAGE
                loadedBook.isAudio -> BookInfoEditType.AUDIO
                else -> BookInfoEditType.TEXT
            }
            val kinds = loadedBook.kind
                ?.split(",", "\n")
                ?.filter { it.isNotBlank() }
                .orEmpty()
                .toImmutableList()
            _uiState.value = BookInfoEditUiState(
                name = loadedBook.name,
                author = loadedBook.author,
                coverUrl = loadedBook.getDisplayCover(),
                intro = loadedBook.getDisplayIntro(),
                remark = loadedBook.remark,
                kindList = kinds,
                originalKindList = kinds,
                selectedType = selectedType,
                fixedType = loadedBook.config.fixedType,
                isLoaded = true,
            )
        }
    }

    private fun resetKinds() {
        _uiState.update { it.copy(kindList = it.originalKindList) }
    }

    private fun resetCover() {
        _uiState.update { it.copy(coverUrl = book?.coverUrl ?: "") }
    }

    private fun save() {
        val currentBook = book
        if (currentBook == null) {
            _effects.tryEmit(BookInfoEditEffect.SaveSucceeded)
            return
        }
        val currentState = _uiState.value
        viewModelScope.launch(ioDispatcher) {
            try {
                val oldBook = currentBook.copy()
                currentBook.name = currentState.name
                currentBook.author = currentState.author
                currentBook.remark = currentState.remark
                val local = if (currentBook.isLocal) BookType.local else 0
                val bookType = when (currentState.selectedType) {
                    BookInfoEditType.IMAGE -> BookType.image or local
                    BookInfoEditType.AUDIO -> BookType.audio or local
                    else -> BookType.text or local
                }
                currentBook.removeType(BookType.local, BookType.image, BookType.audio, BookType.text)
                currentBook.addType(bookType)
                currentBook.config.fixedType = currentState.fixedType
                currentBook.customCoverUrl =
                    if (currentState.coverUrl == currentBook.coverUrl) null else currentState.coverUrl
                currentBook.customIntro =
                    if (currentState.intro == currentBook.intro) null else currentState.intro
                currentBook.kind = currentState.kindList.joinToString(",")
                updateCacheFolder(oldBook, currentBook)

                if (ReadBook.book?.bookUrl == currentBook.bookUrl) {
                    ReadBook.book = currentBook
                }
                bookStore.updateBook(currentBook)
                _effects.tryEmit(BookInfoEditEffect.SaveSucceeded)
            } catch (e: CancellationException) {
                throw e
            } catch (it: Throwable) {
                _effects.tryEmit(BookInfoEditEffect.SaveFailed)
                if (it is SQLiteConstraintException) {
                    AppLog.put("书籍信息保存失败，存在相同书名作者书籍\n$it", it, true)
                } else {
                    AppLog.put("书籍信息保存失败\n$it", it, true)
                }
            }
        }
    }

    private fun saveCoverImage(uri: Uri) {
        execute(context = ioDispatcher) {
            runCatching {
                val suffix = context.contentResolver.getType(uri)?.substringAfterLast("/") ?: "jpg"
                val coversDir = FileUtils.createFolderIfNotExist(context.externalFiles, "covers")
                val tempFile = File(coversDir, "${System.currentTimeMillis()}.tmp")
                uri.inputStream(context).getOrThrow().use { inputStream ->
                    FileOutputStream(tempFile).use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }
                val md5 = tempFile.inputStream().use { MD5Utils.md5Encode(it) }
                val coverFile = File(coversDir, "$md5.$suffix")
                if (coverFile.exists()) {
                    tempFile.delete()
                } else if (!tempFile.renameTo(coverFile)) {
                    tempFile.copyTo(coverFile, overwrite = true)
                    tempFile.delete()
                }
                _uiState.update { it.copy(coverUrl = coverFile.absolutePath) }
            }.onFailure {
                AppLog.put("书籍封面保存失败\n$it", it, true)
            }
        }
    }
}

internal interface BookInfoEditBookStore {
    suspend fun loadBook(bookUrl: String): Book?
    suspend fun updateBook(book: Book)
}

private object AppDbBookInfoEditBookStore : BookInfoEditBookStore {
    override suspend fun loadBook(bookUrl: String): Book? = appDb.bookDao.getBook(bookUrl)

    override suspend fun updateBook(book: Book) {
        appDb.bookDao.update(book)
    }
}
