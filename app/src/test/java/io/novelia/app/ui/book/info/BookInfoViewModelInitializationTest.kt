package io.novelia.app.ui.book.info

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import coil.ImageLoader
import io.novelia.app.data.AppDatabase
import io.novelia.app.data.novelia.NoveliaFavoredFolderStore
import io.novelia.app.data.novelia.api.AuthTokenProvider
import io.novelia.app.data.repository.BookGroupRepository
import io.novelia.app.data.repository.BookRepository
import io.novelia.app.data.repository.ReadRecordRepository
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaSessionGateway
import io.novelia.app.domain.tagdict.TagDictRepository
import io.novelia.app.domain.usecase.ClearBookCacheUseCase
import io.novelia.app.domain.usecase.FindBookshelfConflictUseCase
import io.novelia.app.model.cache.BookInfoMemoryCache
import java.lang.reflect.Proxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import splitties.init.injectAsAppCtx

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class BookInfoViewModelInitializationTest {

    @Test
    fun signedInSessionCanEmitImmediatelyDuringConstruction() = runTest {
        // Match Dispatchers.Main.immediate: the first StateFlow value arrives inline.
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val application = RuntimeEnvironment.getApplication()
        application.injectAsAppCtx()
        val database = Room.inMemoryDatabaseBuilder(application, AppDatabase::class.java).build()
        val imageLoader = ImageLoader.Builder(application).build()
        val sessions = MutableStateFlow<NoveliaSession?>(NoveliaSession(accessToken = "test-token"))
        val auth = object : AuthTokenProvider, NoveliaSessionGateway {
            override suspend fun accessToken() = sessions.value?.accessToken
            override suspend fun getSession() = sessions.value
            override fun observeSession() = sessions
        }
        var viewModel: BookInfoViewModel? = null
        try {
            val records = ReadRecordRepository(database.readRecordDao, database)
            val books = BookRepository(database.bookDao, database.bookChapterDao)
            val vm = BookInfoViewModel(
                application = application,
                readRecordRepository = records,
                clearBookCacheUseCase = ClearBookCacheUseCase(unusedDependency()),
                bookGroupRepository = BookGroupRepository(database.bookGroupDao),
                imageLoader = imageLoader,
                noveliaShelfGateway = unusedDependency(),
                noveliaFavoredFolderStore = NoveliaFavoredFolderStore(),
                authTokenProvider = auth,
                bookInfoMemoryCache = BookInfoMemoryCache(),
                tagDictRepository = TagDictRepository(unusedDependency()),
                findBookshelfConflictUseCase = FindBookshelfConflictUseCase(books),
                bookRepository = books,
            )
            viewModel = vm
            assertTrue(vm.uiState.value.isLoggedIn)
            assertFalse(vm.uiState.value.hasChapters)
            sessions.value = null
            assertFalse(vm.uiState.value.isLoggedIn)
        } finally {
            viewModel?.viewModelScope?.cancel()
            imageLoader.shutdown()
            database.close()
            Dispatchers.resetMain()
        }
    }

    private inline fun <reified T> unusedDependency(): T = Proxy.newProxyInstance(
        T::class.java.classLoader,
        arrayOf(T::class.java),
    ) { _, method, _ -> error("Unexpected dependency call: ${method.name}") } as T
}
