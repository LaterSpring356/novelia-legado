package io.novelia.app.ui.main

import android.app.Application
import android.content.Intent
import io.novelia.app.ui.main.novelia.discover.DiscoverSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SearchIntentSectionTest {
    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun exclusionSearchFromWenkuCompatibilityActivityKeepsItsSection() {
        val intent = MainIntent.createSearchIntent(
            RuntimeEnvironment.getApplication(), key = "-異世界$", section = DiscoverSection.Wenku,
        )
        val route = MainNavigator.resolveStartRoute(intent) as MainRouteSearch
        assertEquals("-異世界$", route.key)
        assertEquals(DiscoverSection.Wenku, route.section)
    }

    @Test
    fun oldSearchIntentCanOmitSection() {
        val route = MainNavigator.resolveStartRoute(
            Intent().putExtra(MainIntent.EXTRA_START_ROUTE, MainRouteConst.ROUTE_SEARCH),
        ) as MainRouteSearch
        assertEquals(null, route.section)
    }
}
