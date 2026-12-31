package io.novelia.app.ui.main

import androidx.compose.material3.adaptive.HingeInfo
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategyScope
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListDetailSceneStrategyTest {
    private fun entry(
        key: NavKey,
        metadata: Map<String, Any> = emptyMap(),
    ): NavEntry<NavKey> = NavEntry(key = key, metadata = metadata) {}

    private fun ListDetailSceneStrategy.calculate(
        entries: List<NavEntry<NavKey>>,
    ): ListDetailScene? = calculateScene(entries) as? ListDetailScene

    private fun ListDetailSceneStrategy.calculateScene(
        entries: List<NavEntry<NavKey>>,
    ): Scene<NavKey>? = with(this) {
        SceneStrategyScope<NavKey>().calculateScene(entries)
    }

    @Test
    fun selectingFromSettingsRootAppendsTheDetail() {
        val backStack = mutableListOf<NavKey>(MainRouteHome, MainRouteSettings)

        selectSettingsChild(backStack, MainRouteSettingsTheme)

        assertEquals(
            listOf<NavKey>(MainRouteHome, MainRouteSettings, MainRouteSettingsTheme),
            backStack,
        )
    }

    @Test
    fun selectingAnotherCategoryReplacesTheExistingDetail() {
        val backStack = mutableListOf<NavKey>(
            MainRouteHome,
            MainRouteSettings,
            MainRouteSettingsTheme,
        )

        selectSettingsChild(backStack, MainRouteSettingsOther)

        assertEquals(
            listOf<NavKey>(MainRouteHome, MainRouteSettings, MainRouteSettingsOther),
            backStack,
        )
    }

    @Test
    fun containerPaneKeepsRoomForDetailPane() {
        assertEquals(420.dp, listPaneWidthOf(totalWidth = 1000.dp, isContainer = true))
        assertEquals(376.dp, listPaneWidthOf(totalWidth = 760.dp, isContainer = true))
        assertEquals(360.dp, listPaneWidthOf(totalWidth = 640.dp, isContainer = false))
    }

    @Test
    fun contentBoundsRespectSystemInsets() {
        assertEquals(
            Rect(10f, 20f, 190f, 280f),
            mainContentBounds(
                size = DpSize(200.dp, 300.dp),
                leftInset = 10f,
                topInset = 20f,
                rightInset = 10f,
                bottomInset = 20f,
            ),
        )
    }

    @Test
    fun separatingVerticalHingeBecomesPaneGap() {
        val environment = MainAdaptiveLayoutEnvironment(
            bounds = Rect(0f, 0f, 1000f, 800f),
            windowSize = DpSize(1000.dp, 800.dp),
            hinges = persistentListOf(
                HingeInfo(
                    Rect(495f, 0f, 505f, 800f),
                    isFlat = true,
                    isVertical = true,
                    isSeparating = true,
                    isOccluding = false,
                )
            ),
        )

        val layout = environment.paneLayout(isContainer = false)

        assertNotNull(layout)
        assertTrue(requireNotNull(layout).usesHinge)
        assertEquals(483f, layout.listBounds.right)
        assertEquals(517f, layout.detailBounds.left)
    }

    @Test
    fun detailPaneExposesItsActualWindowBounds() {
        val layout = MainPaneLayout(
            listBounds = Rect(0f, 0f, 420f, 800f),
            detailBounds = Rect(420f, 0f, 1280f, 800f),
            usesHinge = false,
        )

        val bounds = detailPaneBoundsOf(layout)

        assertEquals(420f, bounds.leftDp, 0.01f)
        assertEquals(860f, bounds.widthDp, 0.01f)

        val halfExpanded = detailPaneBoundsOf(layout, progress = 0.5f)
        assertEquals(850f, halfExpanded.leftDp, 0.01f)
        assertEquals(860f, halfExpanded.widthDp, 0.01f)
    }

    @Test
    fun enteringFromSinglePaneExpandsTheLeftPane() {
        assertEquals(
            PaneArrival.Expand,
            paneArrival(previous = null, next = "home" to "settings"),
        )
    }

    @Test
    fun keepingTheSamePairDoesNotReplayTheAnimation() {
        assertEquals(
            PaneArrival.Settled,
            paneArrival(previous = "home" to "settings", next = "home" to "settings"),
        )
    }

    @Test
    fun switchingOnlyTheDetailKeepsTheLeftPaneSettled() {
        assertEquals(
            PaneArrival.Swap,
            paneArrival(previous = "home" to "settings", next = "home" to "dict"),
        )
    }

    @Test
    fun drillingIntoASecondLevelPromotesThePreviousDetail() {
        assertEquals(
            PaneArrival.Promote,
            paneArrival(previous = "home" to "settings", next = "settings" to "theme"),
        )
    }

    @Test
    fun unrelatedPairsReplaceWithoutMorphing() {
        assertEquals(
            PaneArrival.Replace,
            paneArrival(previous = "explore" to "book", next = "home" to "settings"),
        )
    }

    @Test
    fun listPaneWidthStaysStableWhilePredictiveBackMovesTheDetailPane() {
        val layout = MainPaneLayout(
            listBounds = Rect(0f, 0f, 420f, 800f),
            detailBounds = Rect(444f, 0f, 1280f, 800f),
            usesHinge = false,
        )

        assertEquals(420f, resolveListPaneWidthDp(layout, 1f, 0f), 0.01f)
        assertEquals(420f, resolveListPaneWidthDp(layout, 1f, 0.2f), 0.01f)
        assertEquals(420f, resolveListPaneWidthDp(layout, 1f, 0.8f), 0.01f)
        assertEquals(1280f, resolveListPaneWidthDp(layout, 0f, 0f), 0.01f)
        assertEquals(850f, resolveListPaneWidthDp(layout, 0.5f, 0f), 0.01f)
    }

    @Test
    fun splitBackMotionNeverCreatesAnEmptyDetailPane() {
        assertEquals(SplitDetailBackMotion(0f, 1f, 1f), splitDetailBackMotion(0f))
        val fullyRetreated = splitDetailBackMotion(1f)
        assertEquals(0.035f, fullyRetreated.translationFraction, 0.0001f)
        assertEquals(0.985f, fullyRetreated.scale, 0.0001f)
        assertEquals(0.88f, fullyRetreated.alpha, 0.0001f)
        assertEquals(fullyRetreated, splitDetailBackMotion(2f))
    }

    @Test
    fun contentDetailChainKeepsTheOwningListInTheLeftPane() {
        val home = entry(MainRouteHome, ListDetailSceneStrategy.containerPane())
        val firstBook = entry(
            MainRouteBookInfo(name = null, author = null, bookUrl = "book-a"),
            ListDetailSceneStrategy.detailPane(),
        )
        val relatedBook = entry(
            MainRouteBookInfo(name = null, author = null, bookUrl = "book-b"),
            ListDetailSceneStrategy.detailPane(),
        )

        val pair = listDetailEntries(listOf(home, firstBook, relatedBook))

        assertEquals(home, pair?.first)
        assertEquals(relatedBook, pair?.second)
    }

    @Test
    fun aGenuineListOwnsTheDetailItOpens() {
        val home = entry(MainRouteHome, ListDetailSceneStrategy.containerPane())
        val search = entry(
            MainRouteNoveliaForumSearch(category = "novel"),
            ListDetailSceneStrategy.listAndDetailPane(),
        )
        val article = entry(
            MainRouteNoveliaForumArticle("article-1"),
            ListDetailSceneStrategy.detailPane(),
        )

        val pair = listDetailEntries(listOf(home, search, article))

        assertEquals(search, pair?.first)
        assertEquals(article, pair?.second)
    }

    @Test
    fun aPromotedSystemListStillOwnsItsContentDetail() {
        val home = entry(MainRouteHome, ListDetailSceneStrategy.containerPane())
        val settings = entry(MainRouteSettings, ListDetailSceneStrategy.promotePane())
        val cache = entry(
            MainRouteCache(groupId = 1L),
            ListDetailSceneStrategy.promotePane(),
        )
        val book = entry(
            MainRouteBookInfo(name = null, author = null, bookUrl = "book-a"),
            ListDetailSceneStrategy.detailPane(),
        )

        val pair = listDetailEntries(listOf(home, settings, cache, book))

        assertEquals(cache, pair?.first)
        assertEquals(book, pair?.second)
    }

    @Test
    fun structuralDrilldownPromotesTheImmediateParent() {
        val home = entry(MainRouteHome, ListDetailSceneStrategy.containerPane())
        val settings = entry(MainRouteSettings, ListDetailSceneStrategy.promotePane())
        val theme = entry(MainRouteSettingsTheme, ListDetailSceneStrategy.promotePane())

        val pair = listDetailEntries(listOf(home, settings, theme))

        assertEquals(settings, pair?.first)
        assertEquals(theme, pair?.second)
    }

    @Test
    fun settingsRootKeepsHomeAsItsOwningList() {
        val home = entry(MainRouteHome, ListDetailSceneStrategy.containerPane())
        val settings = entry(MainRouteSettings, ListDetailSceneStrategy.promotePane())

        val pair = listDetailEntries(listOf(home, settings))

        assertEquals(home, pair?.first)
        assertEquals(settings, pair?.second)
    }

    @Test
    fun settingsChildKeepsHomeContainerForTheGlobalRail() {
        val home = entry(MainRouteHome, ListDetailSceneStrategy.containerPane())
        val settings = entry(MainRouteSettings, ListDetailSceneStrategy.promotePane())
        val performance = entry(
            MainRouteSettingsPerformance,
            ListDetailSceneStrategy.containerChildPane(),
        )

        val pair = listDetailEntries(listOf(home, settings, performance))

        assertEquals(home, pair?.first)
        assertEquals(performance, pair?.second)
    }

    @Test
    fun settingsChildFallsBackToItsParentWithoutAHomeContainer() {
        val settings = entry(MainRouteSettings, ListDetailSceneStrategy.promotePane())
        val performance = entry(
            MainRouteSettingsPerformance,
            ListDetailSceneStrategy.containerChildPane(),
        )

        val pair = listDetailEntries(listOf(settings, performance))

        assertEquals(settings, pair?.first)
        assertEquals(performance, pair?.second)
    }

    @Test
    fun splitSceneKeepsPredictiveHistoryOutOfNav3() {
        val strategy = ListDetailSceneStrategy(
            isEnabled = { true },
            stackSize = { 2 },
            environment = {
                MainAdaptiveLayoutEnvironment(
                    bounds = Rect(0f, 0f, 1000f, 800f),
                    windowSize = DpSize(1000.dp, 800.dp),
                    hinges = persistentListOf(),
                )
            },
        )
        val scene = checkNotNull(
            strategy.calculate(
                listOf(
                    entry(MainRouteHome, ListDetailSceneStrategy.containerPane()),
                    entry(MainRouteSettings, ListDetailSceneStrategy.detailPane()),
                ),
            ),
        )

        assertTrue(scene.previousEntries.isEmpty())
    }

    @Test
    fun repeatedSceneSolvesKeepTheInitialExpandArrival() {
        val strategy = ListDetailSceneStrategy(
            isEnabled = { true },
            stackSize = { 2 },
        )
        val entries = listOf(
            entry(MainRouteHome, ListDetailSceneStrategy.containerPane()),
            entry(MainRouteSettings, ListDetailSceneStrategy.detailPane()),
        )

        assertNotNull(listDetailEntries(entries))
        val first = checkNotNull(strategy.calculate(entries))
        assertEquals(PaneArrival.Expand, first.arrival)

        val second = checkNotNull(strategy.calculate(entries))
        assertEquals(PaneArrival.Expand, second.arrival)
    }

    @Test
    fun selectingSearchResultKeepsSearchAsTheListPane() {
        val backStack = mutableListOf<NavKey>(
            MainRouteHome,
            MainRouteSettings,
            MainRouteSettingsSearch,
        )

        selectSettingsSearchResult(backStack, MainRouteSettingsTheme)
        selectSettingsSearchResult(backStack, MainRouteSettingsOther)

        assertEquals(
            listOf<NavKey>(
                MainRouteHome,
                MainRouteSettings,
                MainRouteSettingsSearch,
                MainRouteSettingsOther,
            ),
            backStack,
        )
    }

    @Test
    fun selectingTheCurrentSearchResultDoesNotDuplicateIt() {
        val backStack = mutableListOf<NavKey>(
            MainRouteHome,
            MainRouteSettings,
            MainRouteSettingsSearch,
            MainRouteSettingsTheme,
        )

        selectSettingsSearchResult(backStack, MainRouteSettingsTheme)

        assertEquals(4, backStack.size)
    }
    @Test
    fun homeSearchUsesDedicatedSceneAndSearchRemainsNestedListPane() {
        val environment = MainAdaptiveLayoutEnvironment(
            bounds = Rect(0f, 0f, 1000f, 800f),
            windowSize = DpSize(1000.dp, 800.dp),
            hinges = persistentListOf(),
        )
        val home = entry(MainRouteHome, ListDetailSceneStrategy.containerPane())
        val search = entry(
            MainRouteSearch(key = null),
            ListDetailSceneStrategy.listAndDetailPane() +
                ListDetailSceneStrategy.containerPane() +
                ListDetailSceneStrategy.dynamicPairKey(),
        )
        val book = entry(
            MainRouteBookInfo(name = null, author = null, bookUrl = "book-a"),
            ListDetailSceneStrategy.detailPane(),
        )
        val strategy = ListDetailSceneStrategy(
            isEnabled = { true },
            stackSize = { 2 },
            environment = { environment },
        )

        val searchScene = strategy.calculateScene(listOf(home, search))
        assertTrue(searchScene is HomeSearchScene)
        assertEquals(listOf(home, search), searchScene?.entries)
        assertEquals(home.contentKey, searchScene?.key)

        val nested = strategy.calculateScene(listOf(home, search, book)) as ListDetailScene
        assertEquals(search, nested.entries.first())
        assertEquals(book, nested.entries.last())
    }
}
