package io.novelia.app.ui.main

import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * 论坛个人页是 MainRouteHome 之上的普通压栈路由。
 * navigateToRoute 的 when 没有 else 分支：漏登记的路由会被静默丢弃（点了没反应）。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainNavigatorTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        // MainNavigator 在对象初始化时就建了 Dispatchers.Main 作用域，JVM 单测需先装主调度器。
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `forum profile route is pushed on top of home`() {
        val backStack = mutableListOf<NavKey>(MainRouteHome)

        MainNavigator.navigateToRoute(backStack, MainRouteNoveliaForumProfile)

        assertEquals(
            listOf<NavKey>(MainRouteHome, MainRouteNoveliaForumProfile),
            backStack,
        )
    }

    @Test
    fun `forum profile route is pushed from a forum article`() {
        val backStack = mutableListOf<NavKey>(MainRouteHome, MainRouteNoveliaForumArticle("42"))

        MainNavigator.navigateToRoute(backStack, MainRouteNoveliaForumProfile)

        assertEquals(3, backStack.size)
        assertEquals(MainRouteNoveliaForumProfile, backStack.last())
    }

    @Test
    fun `novelia auth route is pushed from book info`() {
        val backStack = mutableListOf<NavKey>(
            MainRouteHome,
            MainRouteBookInfo(name = null, author = null, bookUrl = "novelia://wenku/1"),
        )

        MainNavigator.navigateToRoute(backStack, MainRouteNoveliaAuth("bookInfo"))

        assertEquals(
            listOf<NavKey>(
                MainRouteHome,
                MainRouteBookInfo(name = null, author = null, bookUrl = "novelia://wenku/1"),
                MainRouteNoveliaAuth("bookInfo"),
            ),
            backStack,
        )
    }

    /**
     * 私密设置可从 Home / 阅读器 / 书籍详情进入，返回应回到来处，
     * 因此只能压栈，不能像其它设置子页那样 clear 重建 Home→Settings。
     */
    @Test
    fun `private settings route is pushed on top of the current screen`() {
        val backStack = mutableListOf<NavKey>(MainRouteHome, MainRouteAbout)

        MainNavigator.navigateToRoute(backStack, MainRouteSettingsPrivate)

        assertEquals(
            listOf<NavKey>(MainRouteHome, MainRouteAbout, MainRouteSettingsPrivate),
            backStack,
        )
    }

    @Test
    fun `settings search route is pushed from the settings root`() {
        val backStack = mutableListOf<NavKey>(MainRouteHome, MainRouteSettings)

        MainNavigator.navigateToRoute(backStack, MainRouteSettingsSearch)

        assertEquals(
            listOf<NavKey>(MainRouteHome, MainRouteSettings, MainRouteSettingsSearch),
            backStack,
        )
    }

    @Test
    fun `book page routes are pushed on top of reader`() {
        val reader = MainRouteReadBook(bookUrl = "book-url")
        val backStack = mutableListOf<NavKey>(MainRouteHome, reader)

        MainNavigator.navigateToRoute(backStack, MainRouteToc("book-url"))

        assertEquals(
            listOf<NavKey>(MainRouteHome, reader, MainRouteToc("book-url")),
            backStack,
        )
    }

    @Test
    fun `replace edit route is pushed on top of replace rules`() {
        val rules = MainRouteReplaceRules(bookUrl = "book-url")
        val edit = MainRouteReplaceEdit(
            io.novelia.app.ui.replace.ReplaceEditRoute(id = 1, pattern = "abc")
        )
        val backStack = mutableListOf<NavKey>(MainRouteHome, rules)

        MainNavigator.navigateToRoute(backStack, edit)

        assertEquals(3, backStack.size)
        assertEquals(edit, backStack.last())
    }

    @Test
    fun `cache maintenance route is pushed from download cache settings`() {
        val backStack = mutableListOf<NavKey>(
            MainRouteHome,
            MainRouteSettings,
            MainRouteSettingsDownloadCache,
        )

        MainNavigator.navigateToRoute(backStack, MainRouteCacheMaintenance)

        assertEquals(
            listOf<NavKey>(
                MainRouteHome,
                MainRouteSettings,
                MainRouteSettingsDownloadCache,
                MainRouteCacheMaintenance,
            ),
            backStack,
        )
    }

    @Test
    fun `switching to another read aloud book keeps current reader below`() {
        val readingA = MainRouteReadBook(bookUrl = "book://a")
        val readingB = MainRouteReadBook(bookUrl = "book://b", showReadAloudControls = true)
        val backStack = mutableListOf<NavKey>(MainRouteHome, readingA)

        MainNavigator.navigateToRoute(backStack, readingB)

        assertEquals(listOf<NavKey>(MainRouteHome, readingA, readingB), backStack)
    }
}
