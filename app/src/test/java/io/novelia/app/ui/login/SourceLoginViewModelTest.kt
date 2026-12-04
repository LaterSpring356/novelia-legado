package io.novelia.app.ui.login

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import io.novelia.app.data.entities.BaseSource
import io.novelia.app.utils.GSON
import io.novelia.app.utils.fromJsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SourceLoginViewModelTest {

    private val application: Application = ApplicationProvider.getApplicationContext()
    private lateinit var mainDispatcher: TestDispatcher

    @Before
    fun setUp() {
        mainDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initializeBuildsDynamicRowsAndHeaderState() = runTest(mainDispatcher.scheduler) {
        val source = fakeSource()
        val viewModel = createViewModel(source)

        viewModel.onIntent(SourceLoginIntent.Initialize(sourceKey = "1"))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.loading)
        assertEquals(SourceLoginMode.Form, state.mode)
        assertTrue(state.title.contains("测试源"))
        assertEquals("guest", state.values["user"])
        assertEquals("a", state.values["mode"])
        assertEquals("on", state.headers["X-Test"])
        assertTrue(state.rows[0] is LoginRowUi.Text)
        assertTrue(state.rows[1] is LoginRowUi.Select)
        assertTrue(state.rows[2] is LoginRowUi.Toggle)
        assertTrue(state.rows[3] is LoginRowUi.Button)
    }

    @Test
    fun selectAndToggleIntentsKeepValuesInSync() = runTest(mainDispatcher.scheduler) {
        val source = fakeSource()
        val viewModel = createViewModel(source)
        viewModel.onIntent(SourceLoginIntent.Initialize(sourceKey = "1"))
        advanceUntilIdle()

        viewModel.onIntent(SourceLoginIntent.SelectValueChanged("mode", "b"))
        viewModel.onIntent(SourceLoginIntent.RunAction("remember"))
        advanceUntilIdle()

        assertEquals("b", viewModel.uiState.value.values["mode"])
        assertEquals("b", viewModel.loginInfo["mode"])
        assertEquals("off", viewModel.uiState.value.values["remember"])
        assertEquals("off", viewModel.loginInfo["remember"])
    }

    @Test
    fun nullJsUpdateResetsRowsToTheirDefaults() = runTest(mainDispatcher.scheduler) {
        val source = fakeSource()
        val viewModel = createViewModel(source)
        viewModel.onIntent(SourceLoginIntent.Initialize(sourceKey = "1"))
        advanceUntilIdle()
        viewModel.onIntent(SourceLoginIntent.ValueChanged("user", "changed"))

        viewModel.updateFromJs(null)
        advanceUntilIdle()

        assertEquals("guest", viewModel.uiState.value.values["user"])
        assertEquals("a", viewModel.uiState.value.values["mode"])
        assertEquals("on", viewModel.uiState.value.values["remember"])
        assertEquals("guest", viewModel.loginInfo["user"])
    }

    @Test
    fun confirmPersistsLoginInfoRunsLoginAndFinishes() = runTest(mainDispatcher.scheduler) {
        val source = fakeSource()
        val viewModel = createViewModel(source)
        val effects = mutableListOf<SourceLoginEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.effects.collect { effects += it }
        }
        viewModel.onIntent(SourceLoginIntent.Initialize(sourceKey = "1"))
        advanceUntilIdle()
        viewModel.onIntent(SourceLoginIntent.ValueChanged("user", "alice"))
        viewModel.onIntent(SourceLoginIntent.ValueCommitted("user"))

        viewModel.onIntent(SourceLoginIntent.Confirm)
        advanceUntilIdle()

        assertTrue(source.loginCalled)
        val saved = GSON.fromJsonObject<Map<String, String>>(source.savedLoginInfo)
            .getOrNull()
        assertNotNull(saved)
        assertEquals("alice", saved?.get("user"))
        assertTrue(effects.any { it is SourceLoginEffect.ShowMessage })
        assertTrue(effects.any { it == SourceLoginEffect.Finish })
    }

    @Test
    fun failedLoginKeepsDraftAndBackSavesItAgain() = runTest(mainDispatcher.scheduler) {
        val source = fakeSource(loginFailure = IllegalStateException("denied"))
        val viewModel = createViewModel(source)
        val effects = mutableListOf<SourceLoginEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.effects.collect { effects += it }
        }
        viewModel.onIntent(SourceLoginIntent.Initialize(sourceKey = "1"))
        advanceUntilIdle()
        viewModel.onIntent(SourceLoginIntent.ValueChanged("user", "alice"))
        viewModel.onIntent(SourceLoginIntent.ValueCommitted("user"))

        viewModel.onIntent(SourceLoginIntent.Confirm)
        advanceUntilIdle()
        assertEquals(1, source.putLoginInfoCount)
        assertFalse(effects.any { it == SourceLoginEffect.Finish })

        viewModel.onIntent(SourceLoginIntent.Back)
        advanceUntilIdle()

        assertEquals(2, source.putLoginInfoCount)
        assertEquals(1, effects.count { it == SourceLoginEffect.Finish })
    }

    @Test
    fun legacyAndroidIntentEntryPointLoadsHttpTtsSource() = runTest(mainDispatcher.scheduler) {
        val source = fakeSource()
        val viewModel = createViewModel(source)
        var loaded: BaseSource? = null
        var failed = false

        viewModel.initData(
            intent = android.content.Intent()
                .putExtra("type", "httpTts")
                .putExtra("key", "1"),
            success = { loaded = it },
            error = { failed = true },
        )
        advanceUntilIdle()

        assertEquals(source, loaded)
        assertFalse(failed)
    }

    private fun createViewModel(source: BaseSource): SourceLoginViewModel {
        val viewModel = SourceLoginViewModel(application)
        viewModel.ioDispatcher = UnconfinedTestDispatcher(mainDispatcher.scheduler)
        viewModel.sourceLoader = { source }
        viewModel.headerLoader = { it.getHeaderMap(true) }
        viewModel.loginRunner = { it.login() }
        return viewModel
    }

    private fun fakeSource(loginFailure: Throwable? = null): FakeLoginSource {
        return FakeLoginSource(
            loginUi = """
                [
                  {"name":"user","type":"text","default":"guest"},
                  {"name":"mode","type":"select","chars":["a","b"],"default":"a"},
                  {"name":"remember","type":"toggle","chars":["on","off"],"default":"on"},
                  {"name":"submit","type":"button","action":null}
                ]
            """.trimIndent(),
            loginFailure = loginFailure,
        )
    }
}

private class FakeLoginSource(
    override var loginUi: String?,
    private val loginFailure: Throwable? = null,
) : BaseSource {

    override var concurrentRate: String? = null
    override var loginUrl: String? = null
    override var header: String? = null
    override var enabledCookieJar: Boolean? = null
    override var jsLib: String? = null

    var loginCalled = false
    var savedLoginInfo: String? = null
    var putLoginInfoCount = 0

    override fun getTag(): String = "测试源"

    override fun getKey(): String = "https://example.com"

    override fun getLoginInfoMap(): MutableMap<String, String> = mutableMapOf(
        "user" to "guest",
        "mode" to "a",
        "remember" to "on",
    )

    override fun getHeaderMap(hasLoginHeader: Boolean): HashMap<String, String> {
        return hashMapOf("X-Test" to "on")
    }

    override fun putLoginInfo(info: String): Boolean {
        putLoginInfoCount += 1
        savedLoginInfo = info
        return true
    }

    override fun login() {
        loginCalled = true
        loginFailure?.let { throw it }
    }
}
