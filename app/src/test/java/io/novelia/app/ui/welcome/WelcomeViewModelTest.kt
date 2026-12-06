package io.novelia.app.ui.welcome

import androidx.lifecycle.SavedStateHandle
import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import io.novelia.app.domain.gateway.WelcomePreferences
import io.novelia.app.domain.gateway.WelcomeSettingsGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WelcomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() { Dispatchers.setMain(dispatcher) }

    @After
    fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun `opening and advancing to tutorial does not complete onboarding`() = runTest(dispatcher) {
        val gateway = MemoryWelcomeSettings()
        val vm = WelcomeViewModel(gateway, SavedStateHandle())
        advanceUntilIdle()
        assertFalse(vm.uiState.value.loading)
        assertEquals(0, vm.uiState.value.step)
        vm.onIntent(WelcomeIntent.Next)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.step)
        vm.onIntent(WelcomeIntent.Next)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.step)
        assertEquals(0, gateway.completions)
    }

    @Test
    fun `language and text sizes are persisted before entering tutorial`() = runTest(dispatcher) {
        val gateway = MemoryWelcomeSettings(WelcomePreferences(step = 1))
        val vm = WelcomeViewModel(gateway, SavedStateHandle())
        advanceUntilIdle()
        vm.onIntent(WelcomeIntent.SetLanguage(NoveliaWebLanguageMode.JpZh))
        vm.onIntent(WelcomeIntent.SetTextSize(26))
        vm.onIntent(WelcomeIntent.SetSecondaryTextSize(18))
        vm.onIntent(WelcomeIntent.Next)
        advanceUntilIdle()
        assertEquals("jp-zh", gateway.preferences.language)
        assertEquals(26, gateway.preferences.textSize)
        assertEquals(18, gateway.preferences.secondaryTextSize)
        assertEquals(2, gateway.preferences.step)
    }

    @Test
    fun `finish marks completed and navigates once despite rapid taps`() = runTest(dispatcher) {
        val gateway = MemoryWelcomeSettings(WelcomePreferences(step = 2))
        val vm = WelcomeViewModel(gateway, SavedStateHandle())
        val effects = mutableListOf<WelcomeEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effects.collect { effects += it } }
        advanceUntilIdle()
        vm.onIntent(WelcomeIntent.Next)
        vm.onIntent(WelcomeIntent.Next)
        advanceUntilIdle()
        assertEquals(1, gateway.completions)
        assertEquals(listOf(WelcomeEffect.Finished), effects)
    }

    @Test
    fun `back preserves reading choices and does not finish`() = runTest(dispatcher) {
        val gateway = MemoryWelcomeSettings(WelcomePreferences(step = 1))
        val vm = WelcomeViewModel(gateway, SavedStateHandle())
        advanceUntilIdle()
        vm.onIntent(WelcomeIntent.SetLanguage(NoveliaWebLanguageMode.Zh))
        vm.onIntent(WelcomeIntent.SetTextSize(24))
        vm.onIntent(WelcomeIntent.Back)
        advanceUntilIdle()
        vm.onIntent(WelcomeIntent.Next)
        advanceUntilIdle()
        assertEquals(NoveliaWebLanguageMode.Zh, vm.uiState.value.language)
        assertEquals(24, vm.uiState.value.textSize)
        assertEquals(0, gateway.completions)
    }

    @Test
    fun `saved drafts survive recreation and persisted step survives fresh launch`() = runTest(dispatcher) {
        val gateway = MemoryWelcomeSettings(WelcomePreferences(step = 1))
        val savedState = SavedStateHandle()
        val vm = WelcomeViewModel(gateway, savedState)
        advanceUntilIdle()
        vm.onIntent(WelcomeIntent.SetLanguage(NoveliaWebLanguageMode.Jp))
        vm.onIntent(WelcomeIntent.SetTextSize(28))
        vm.onIntent(WelcomeIntent.SetSecondaryTextSize(17))
        val recreated = WelcomeViewModel(gateway, savedState)
        advanceUntilIdle()
        assertEquals(NoveliaWebLanguageMode.Jp, recreated.uiState.value.language)
        assertEquals(28, recreated.uiState.value.textSize)
        assertEquals(17, recreated.uiState.value.secondaryTextSize)
        recreated.onIntent(WelcomeIntent.Next)
        advanceUntilIdle()
        val relaunched = WelcomeViewModel(gateway, SavedStateHandle())
        advanceUntilIdle()
        assertEquals(2, relaunched.uiState.value.step)
        assertEquals(NoveliaWebLanguageMode.Jp, relaunched.uiState.value.language)
        assertEquals(28, relaunched.uiState.value.textSize)
        assertEquals(17, relaunched.uiState.value.secondaryTextSize)
    }

    @Test
    fun `failed preference save stays on current step and permits retry`() = runTest(dispatcher) {
        val gateway = MemoryWelcomeSettings(WelcomePreferences(step = 1)).apply { failSave = true }
        val vm = WelcomeViewModel(gateway, SavedStateHandle())
        advanceUntilIdle()
        vm.onIntent(WelcomeIntent.Next)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.step)
        assertEquals(0, gateway.completions)
        assertFalse(vm.uiState.value.saving)
        gateway.failSave = false
        vm.onIntent(WelcomeIntent.Next)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.step)
    }

    @Test
    fun `load failure can be retried without marking complete`() = runTest(dispatcher) {
        val gateway = MemoryWelcomeSettings().apply { failLoad = true }
        val vm = WelcomeViewModel(gateway, SavedStateHandle())
        advanceUntilIdle()
        assertTrue(vm.uiState.value.loadFailed)
        vm.onIntent(WelcomeIntent.Next)
        assertEquals(0, gateway.completions)
        gateway.failLoad = false
        vm.onIntent(WelcomeIntent.Retry)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.loadFailed)
        assertFalse(vm.uiState.value.loading)
    }

    @Test
    fun `practice changes are isolated from actual reading settings`() = runTest(dispatcher) {
        val gateway = MemoryWelcomeSettings(WelcomePreferences(step = 2))
        val vm = WelcomeViewModel(gateway, SavedStateHandle())
        advanceUntilIdle()
        vm.onIntent(WelcomeIntent.PracticeTurnPage(1))
        vm.onIntent(WelcomeIntent.PracticeToggleMenu)
        assertEquals(2, vm.uiState.value.practicePage)
        assertTrue(vm.uiState.value.practiceMenuVisible)
        vm.onIntent(WelcomeIntent.PracticeTurnPage(-1))
        assertEquals(1, vm.uiState.value.practicePage)
        assertFalse(vm.uiState.value.practiceMenuVisible)
        assertEquals(0, gateway.readingSaves)
        assertEquals(0, gateway.completions)
    }

    private class MemoryWelcomeSettings(var preferences: WelcomePreferences = WelcomePreferences()) : WelcomeSettingsGateway {
        var completions = 0
        var readingSaves = 0
        var failSave = false
        var failLoad = false
        override suspend fun load(): WelcomePreferences {
            check(!failLoad)
            return preferences
        }
        override fun setThemeMode(value: String) { preferences = preferences.copy(themeMode = value) }
        override fun setAppTheme(value: String): Boolean {
            preferences = preferences.copy(appTheme = value)
            return true
        }
        override suspend fun saveReadingPreferences(
            language: String,
            textSize: Int,
            secondaryTextSize: Int,
        ) {
            check(!failSave)
            readingSaves++
            preferences = preferences.copy(
                language = language,
                textSize = textSize,
                secondaryTextSize = secondaryTextSize,
            )
        }
        override suspend fun saveStep(step: Int) { preferences = preferences.copy(step = step) }
        override suspend fun complete() { completions++ }
    }
}
