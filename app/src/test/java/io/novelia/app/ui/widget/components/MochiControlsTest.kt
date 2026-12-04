package io.novelia.app.ui.widget.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.click
import androidx.compose.ui.unit.dp
import io.novelia.app.domain.model.settings.AppShellSettings
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.ui.theme.AppTheme
import io.novelia.app.ui.widget.components.button.PrimaryButton
import io.novelia.app.ui.widget.components.button.SecondaryButton
import io.novelia.app.ui.widget.components.button.ToggleChip
import io.novelia.app.ui.main.novelia.forum.ForumSurfaceCard
import io.novelia.app.ui.widget.components.checkBox.AppCheckbox
import io.novelia.app.ui.widget.components.menuItem.LocalUseWindowPopupForMochiMenu
import io.novelia.app.ui.widget.components.settingItem.DropdownListSettingItem
import io.novelia.app.ui.widget.components.settingItem.SwitchSettingItem
import io.novelia.app.ui.widget.components.tabRow.AppTabRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import splitties.init.injectAsAppCtx
import coil.ImageLoader
import kotlinx.coroutines.flow.MutableStateFlow

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w398dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class MochiControlsTest {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication().also { it.injectAsAppCtx() }
        stopKoin()
        startKoin {
            modules(module {
                single { ImageLoader(context) }
                single<AppUiConfigurationGateway> {
                    val configuration = AppUiConfiguration()
                    object : AppUiConfigurationGateway {
                        override val currentConfiguration = configuration
                        override val configuration = MutableStateFlow(configuration)

                        override fun synchronizeSystemDarkTheme(isDarkTheme: Boolean) = Unit
                    }
                }
            })
        }
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    private fun show(
        engine: String = "mochi",
        content: @Composable () -> Unit,
    ) {
        RuntimeEnvironment.getApplication().injectAsAppCtx()
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = engine),
                ),
                darkTheme = false,
            ) {
                Column(Modifier.width(360.dp)) { content() }
            }
        }
    }

    @Test
    @Config(sdk = [26])
    fun minimumAndroidVersionSupportsTheBasicControls() {
        val checked = mutableStateOf(false)
        val value = mutableFloatStateOf(0f)
        var presses = 0
        show {
            PrimaryButton({ presses++ }, text = "Save")
            AdaptiveSwitch(checked.value, { checked.value = it }, Modifier.testTag("switch"))
            AppSlider(value.floatValue, { value.floatValue = it }, Modifier.testTag("slider"))
        }
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithTag("switch").performClick()
        compose.onNodeWithTag("slider").performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        compose.runOnIdle {
            assertEquals(1, presses)
            assertTrue(checked.value)
            assertEquals(0.5f, value.floatValue)
        }
    }

    @Test
    fun buttonsKeepNamesAndSupportPointerKeyboardAndDisabledState() {
        val enabled = mutableStateOf(true)
        var saves = 0
        var cancels = 0
        show {
            PrimaryButton({ saves++ }, enabled = enabled.value, text = "Save")
            SecondaryButton({ cancels++ }, text = "Cancel")
        }
        val save = compose.onNodeWithText("Save")
        save.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        save.performClick()
        save.performTouchInput { click() }
        save.performSemanticsAction(SemanticsActions.RequestFocus) { it() }
        save.performKeyInput { pressKey(Key.Enter) }
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle {
            assertEquals(3, saves)
            assertEquals(1, cancels)
            enabled.value = false
        }
        save.assertIsNotEnabled().performTouchInput { click() }
        compose.runOnIdle { assertEquals(3, saves) }
    }

    @Test
    fun settingRowExposesOneToggleAndEachTapChangesTheValueOnce() {
        val checked = mutableStateOf(false)
        var changes = 0
        show {
            SwitchSettingItem("Feature", checked = checked.value, onCheckedChange = {
                checked.value = it
                changes++
            })
        }
        compose.onAllNodes(isToggleable()).assertCountEquals(1)
        val row = compose.onNodeWithText("Feature").assertIsOff()
        row.performClick().assertIsOn()
        row.performTouchInput { click() }
        row.assertIsOff()
        compose.runOnIdle { assertEquals(2, changes) }
    }

    @Test
    fun dropdownSettingOpensAndChangesTheSelectedEngine() {
        val selected = mutableStateOf("mochi")
        show {
            DropdownListSettingItem(
                title = "Theme Style",
                selectedValue = selected.value,
                displayEntries = arrayOf("Material Design", "Miuix", "Mochi"),
                entryValues = arrayOf("material", "miuix", "mochi"),
                onValueChange = { selected.value = it },
            )
        }
        compose.onNodeWithText("Theme Style").performClick()
        compose.onNodeWithText("Miuix").performClick()
        compose.runOnIdle { assertEquals("miuix", selected.value) }
    }

    @Test
    fun composeEngineDropdownSwitchesMochiToMaterialInAWindowPopup() {
        val engine = mutableStateOf("mochi")
        compose.setContent {
            AppTheme(
                configuration = AppUiConfiguration(
                    appShell = AppShellSettings(composeEngine = engine.value),
                ),
                darkTheme = false,
            ) {
                CompositionLocalProvider(LocalUseWindowPopupForMochiMenu provides true) {
                    Column(Modifier.width(360.dp)) {
                        DropdownListSettingItem(
                            title = "Theme Style",
                            selectedValue = engine.value,
                            displayEntries = arrayOf("Material Design", "Mochi"),
                            entryValues = arrayOf("material", "mochi"),
                            onValueChange = { engine.value = it },
                        )
                    }
                }
            }
        }
        compose.onNodeWithText("Theme Style").performClick()
        compose.onNodeWithText("Material Design").performClick()
        compose.runOnIdle { assertEquals("material", engine.value) }
    }

    @Test
    fun mochiTabRowKeepsUpstreamSelectionBehavior() {
        val selected = mutableStateOf(0)
        show {
            AppTabRow(
                tabTitles = listOf("One", "Two", "Three"),
                selectedTabIndex = selected.value,
                onTabSelected = { selected.value = it },
            )
        }
        compose.onNodeWithText("Two").performClick()
        compose.runOnIdle { assertEquals(1, selected.value) }
    }

    @Test
    fun mochiToggleChipUsesCardPressTarget() {
        val selected = mutableStateOf(false)
        show {
            ToggleChip(
                label = "Tag",
                selected = selected.value,
                onToggle = { selected.value = !selected.value },
            )
        }
        compose.onNodeWithText("Tag").performClick()
        compose.runOnIdle { assertTrue(selected.value) }
    }

    @Test
    fun mochiSettingsGroupUsesWhiteLargeContainer() {
        show {
            SplicedColumnGroup(modifier = Modifier.testTag("settings-group")) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                )
            }
        }
        val pixels = compose.onNodeWithTag("settings-group")
            .captureToImage()
            .toPixelMap()
        val color = pixels[pixels.width / 2, pixels.height / 2]
        assertTrue(color.red > 0.95f)
        assertTrue(color.green > 0.95f)
        assertTrue(color.blue > 0.95f)
    }

    @Test
    fun mochiForumSurfaceUsesWhiteCard() {
        show {
            ForumSurfaceCard(modifier = Modifier.testTag("forum-card")) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                )
            }
        }
        val pixels = compose.onNodeWithTag("forum-card")
            .captureToImage()
            .toPixelMap()
        val color = pixels[pixels.width / 2, pixels.height / 2]
        assertTrue(color.red > 0.95f)
        assertTrue(color.green > 0.95f)
        assertTrue(color.blue > 0.95f)
    }

    @Test
    fun materialSettingsGroupStillRenders() {
        show(engine = "material") {
            SplicedColumnGroup(modifier = Modifier.testTag("settings-group-material")) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                )
            }
        }
        compose.onNodeWithTag("settings-group-material").assertExists()
    }

    @Test
    fun miuixSettingsGroupStillRenders() {
        show(engine = "miuix") {
            SplicedColumnGroup(modifier = Modifier.testTag("settings-group-miuix")) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                )
            }
        }
        compose.onNodeWithTag("settings-group-miuix").assertExists()
    }

    @Test
    fun mochiCheckboxExposesOneToggleAndCallsBackOnce() {
        val checked = mutableStateOf(false)
        var changes = 0
        show {
            AppCheckbox(
                checked = checked.value,
                onCheckedChange = {
                    checked.value = it
                    changes++
                },
                modifier = Modifier.testTag("checkbox"),
            )
        }
        compose.onAllNodes(isToggleable()).assertCountEquals(1)
        compose.onNodeWithTag("checkbox").performClick()
        compose.runOnIdle {
            assertTrue(checked.value)
            assertEquals(1, changes)
        }
    }

    @Test
    fun mochiValueStepperUsesNativeButtonsAndKeepsRangeContract() {
        val value = mutableFloatStateOf(2f)
        show {
            ValueStepper(
                value = value.floatValue,
                displayValue = value.floatValue,
                valueRange = 0f..5f,
                onValueChange = { value.floatValue = it },
            )
        }
        compose.onNodeWithContentDescription("Increase").performClick()
        compose.onNodeWithContentDescription("Decrease").performClick()
        compose.runOnIdle { assertEquals(2f, value.floatValue) }
    }

    @Test
    fun mochiAccentColorButtonKeepsAccessibleAction() {
        var clicks = 0
        show {
            AccentColorButton(
                color = 0xFFFF0000.toInt(),
                onClick = { clicks++ },
            )
        }
        compose.onNodeWithContentDescription("Select Color").performClick()
        compose.runOnIdle { assertEquals(1, clicks) }
    }

    @Test
    fun mochiSelectionBottomBarKeepsGlobalAndPrimaryActions() {
        var selects = 0
        var archives = 0
        show {
            SelectionBottomBar(
                onSelectAll = { selects++ },
                onSelectInvert = {},
                primaryAction = ActionItem("Archive", onClick = { archives++ }),
                secondaryActions = emptyList(),
            )
        }
        compose.onNodeWithContentDescription("Select All").performClick()
        compose.onNodeWithContentDescription("Archive").performClick()
        compose.runOnIdle {
            assertEquals(1, selects)
            assertEquals(1, archives)
        }
    }

    @Test
    fun sliderSnapsAccessibilityValuesAndHonorsDisabledState() {
        val value = mutableFloatStateOf(0f)
        val enabled = mutableStateOf(true)
        var finishes = 0
        show {
            AppSlider(
                value = value.floatValue,
                onValueChange = { value.floatValue = it },
                modifier = Modifier.testTag("slider"),
                enabled = enabled.value,
                valueRange = 0f..100f,
                steps = 3,
                onValueChangeFinished = { finishes++ },
            )
        }
        val slider = compose.onNodeWithTag("slider")
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(37f) }
        compose.runOnIdle {
            assertEquals(25f, value.floatValue)
            assertEquals(1, finishes)
            enabled.value = false
        }
        slider.assertIsNotEnabled()
        slider.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.SetProgress))
    }
}
