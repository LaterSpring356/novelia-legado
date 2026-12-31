package io.novelia.app.base

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.constant.EventBus
import io.novelia.app.constant.Theme
import io.novelia.app.help.config.ThemeConfigStore
import io.novelia.app.ui.book.read.eyeProtectionColorFilter
import io.novelia.app.ui.book.read.rememberEyeProtectionActive
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.domain.model.settings.AppUiConfiguration
import io.novelia.app.ui.theme.AppTheme
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.rememberOpaqueColorScheme
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import top.yukonga.miuix.kmp.theme.MiuixTheme
import io.novelia.app.utils.applyAppSystemBars
import io.novelia.app.utils.disableAutoFill
import io.novelia.app.utils.fullScreen
import io.novelia.app.utils.isNightMode
import io.novelia.app.utils.observeEvent
import io.novelia.app.utils.sysConfiguration
import io.novelia.app.utils.themeColor
import io.novelia.app.utils.windowSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

abstract class BaseComposeActivity(
    val fullScreen: Boolean = true,
    private val toolBarTheme: Theme = Theme.Auto,
    private val transparent: Boolean = false,
    private val imageBg: Boolean = true
) : AppCompatActivity(), KoinComponent {

    private val appUiConfigurationGateway by inject<AppUiConfigurationGateway>()
    private var lastUiConfiguration: AppUiConfiguration? = null
    private var latestSystemDarkTheme: Boolean? = null

    @Composable
    protected abstract fun Content()

    override fun onCreate(savedInstanceState: Bundle?) {
        window.decorView.disableAutoFill()
        AppContextWrapper.applyLocaleAndFont(this)

        super.onCreate(savedInstanceState)
        synchronizeSystemDarkTheme()
        lastUiConfiguration = appUiConfigurationGateway.currentConfiguration
        // Compose consumes IME insets; ViewRoot must not pan the window as well.
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        setupSystemBar()
        // Compose 入口
        setContent {
            val uiConfiguration by appUiConfigurationGateway.configuration
                .collectAsStateWithLifecycle(appUiConfigurationGateway.currentConfiguration)
            SideEffect {
                if (lastUiConfiguration != uiConfiguration) {
                    lastUiConfiguration = uiConfiguration
                    if (latestSystemDarkTheme == uiConfiguration.isSystemDarkTheme) {
                        latestSystemDarkTheme = null
                    }
                }
            }
            LaunchedEffect(uiConfiguration.isDarkTheme, uiConfiguration.appShell.showStatusBar) {
                setupSystemBar()
            }
            AppTheme(configuration = uiConfiguration) {
                SyncWindowBackground()
                // 护眼模式全局生效（上游 c4f19d5ce / 223651583 / 854f91ad7）：
                // 手动开关，或「跟随深色模式」且当前为深色；定时段内生效。
                val isDarkTheme = when (ThemeConfig.themeMode) {
                    "1" -> false
                    "2" -> true
                    else -> isSystemInDarkTheme()
                }
                val eyeProtectionActive = rememberEyeProtectionActive(
                    enabled = ThemeConfig.eyeProtectionEnabled,
                    autoNight = ThemeConfig.eyeProtectionAutoNight,
                    isDark = isDarkTheme,
                    schedule = ThemeConfig.eyeProtectionSchedule,
                    startTime = ThemeConfig.eyeProtectionStartTime,
                    endTime = ThemeConfig.eyeProtectionEndTime,
                )
                val hasImageBg = ThemeConfig.hasImageBg(isDarkTheme)
                Box(
                    Modifier
                        .fillMaxSize()
                        .eyeProtectionColorFilter(
                            enabled = eyeProtectionActive,
                            intensity = ThemeConfig.colorTemperature,
                        )
                ) {
                    // status/navigation bar 是透明的；没有背景图时必须在滤镜层内
                    // 画出主题背景，否则系统栏会露出未着色的窗口白底。
                    if (!hasImageBg) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(LegadoTheme.colorScheme.background)
                        )
                    }
                    Content()
                }
            }
        }

        // System-bar visibility is applied before the Compose root is attached. On a cold
        // launch Android may therefore omit the first insets dispatch; the top app bar then
        // draws under the visible status bar until the next configuration change (for example,
        // a rotation). Re-request insets after the root is attached so the first frame matches
        // the rotated layout.
        window.decorView.post {
            ViewCompat.requestApplyInsets(window.decorView)
        }

        // Decode/blur window background off the first-frame path; main-thread
        // stackBlur on a full-screen bitmap collides with Compose first paint.
        if (imageBg) upBackgroundImage()

        observeLiveBus()
    }

    override fun onStart() {
        // 息屏或退到后台时可能错过配置回调，在 Compose 恢复收集前校准系统模式。
        synchronizeSystemDarkTheme()
        super.onStart()
        setupSystemBar()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        // manifest 声明 uiMode 后深浅色切换不再 recreate，需先把新的系统深浅
        // 同步进 AppUiConfiguration，让 Compose 树即时换色。
        synchronizeSystemDarkTheme()
        super.onConfigurationChanged(newConfig)
        // 系统在窗口尺寸变化（小窗/分屏/全屏切换）时会重建 Activity 的 resources 配置，
        // onCreate 里写入的字体缩放被重置，需要重新应用。manifest 声明 uiMode 后，
        // 深浅色切换也走这里而不再 recreate，需同步 Compose 与背景图。
        AppContextWrapper.applyFont(this)
        window.decorView.dispatchConfigurationChanged(newConfig)
        setupSystemBar()
        ViewCompat.requestApplyInsets(window.decorView)
        if (imageBg) {
            upBackgroundImage()
        }
    }

    private fun synchronizeSystemDarkTheme() {
        val nextSystemDark = sysConfiguration.isNightMode
        latestSystemDarkTheme = nextSystemDark
        appUiConfigurationGateway.synchronizeSystemDarkTheme(nextSystemDark)
        if (appUiConfigurationGateway.currentConfiguration.isSystemDarkTheme == nextSystemDark) {
            latestSystemDarkTheme = null
        }
    }

    protected fun isAppDarkTheme(): Boolean = resolveComposeAppDarkTheme(
        configuration = appUiConfigurationGateway.currentConfiguration,
        latestSystemDarkTheme = latestSystemDarkTheme,
    )

    open fun setupSystemBar() {
        WindowCompat.setDecorFitsSystemWindows(window, false)

        if (fullScreen) fullScreen()

        applyAppSystemBars(
            isLightBar = !isAppDarkTheme(),
            showSystemBars = appUiConfigurationGateway.currentConfiguration.appShell.showStatusBar,
        )
        requestSystemBarInsetsAfterVisibilityChange()
    }

    private fun requestSystemBarInsetsAfterVisibilityChange() {
        val decorView = window.decorView
        decorView.postOnAnimation {
            ViewCompat.requestApplyInsets(decorView)
            // WindowInsetsControllerCompat.show()/hide() is asynchronous on Android and on
            // some tablet ROMs the first dispatch still carries the previous bar visibility.
            // A second frame makes the top app bar observe the settled status-bar inset.
            decorView.postOnAnimation {
                ViewCompat.requestApplyInsets(decorView)
            }
        }
    }

    private var windowBgImage: Bitmap? = null
    private var windowBgColor: Int? = null
    private var backgroundLoadGeneration = 0

    open fun upBackgroundImage() {
        val metrics = windowManager.windowSize
        val fingerprint = ThemeConfigStore.getBgImageFingerprint(metrics)
        val generation = ++backgroundLoadGeneration
        if (fingerprint == null) {
            if (windowBgImage != null) {
                windowBgImage = null
                applyWindowBackground()
            }
            return
        }
        lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching { ThemeConfigStore.getBgImage(this@BaseComposeActivity, metrics) }
                    .getOrNull()
            }
            if (
                !isFinishing &&
                !isDestroyed &&
                bitmap != null &&
                generation == backgroundLoadGeneration &&
                ThemeConfigStore.getBgImageFingerprint(metrics) == fingerprint
            ) {
                windowBgImage = bitmap
                applyWindowBackground()
            } else {
                bitmap?.recycle()
                if (
                    !isFinishing &&
                    !isDestroyed &&
                    generation == backgroundLoadGeneration &&
                    ThemeConfigStore.getBgImageFingerprint(metrics) == fingerprint
                ) {
                    windowBgImage = null
                    applyWindowBackground()
                }
            }
        }
    }

    private fun applyWindowBackground() {
        val image = windowBgImage
        fun colorDrawable() =
            (windowBgColor ?: themeColor(com.google.android.material.R.attr.colorSurface)).toDrawable()

        val background = when (resolveWindowBackgroundMode(transparent, image?.hasAlpha())) {
            WindowBackgroundMode.Transparent -> Color.Transparent.toArgb().toDrawable()
            WindowBackgroundMode.Color -> colorDrawable()
            WindowBackgroundMode.Image -> checkNotNull(image).toDrawable(resources)
            WindowBackgroundMode.ImageOnColor -> LayerDrawable(
                arrayOf(colorDrawable(), checkNotNull(image).toDrawable(resources))
            )
        }
        window.setBackgroundDrawable(background)
    }

    /**
     * 窗口背景色与 Compose 主题背景色同步。
     * 透明主题的 Compose 内容会透出窗口底色；普通窗口需保持不透明，避免滚动时残留上一帧。
     */
    @Composable
    private fun SyncWindowBackground() {
        if (transparent) return
        val color = windowBackgroundColor().toArgb()
        SideEffect {
            if (windowBgColor != color) {
                windowBgColor = color
                applyWindowBackground()
            }
        }
    }

    open fun observeLiveBus() {
        observeEvent<String>(EventBus.RECREATE) {
            AppContextWrapper.applyFont(this)
            recreate()
        }
        observeEvent<Boolean>(EventBus.NOTIFY_MAIN) {
            setupSystemBar()
        }
    }

}

internal enum class WindowBackgroundMode { Transparent, Color, Image, ImageOnColor }

/** [imageHasAlpha] 为 null 表示没有可用的背景图。 */
internal fun resolveWindowBackgroundMode(
    transparent: Boolean,
    imageHasAlpha: Boolean?,
): WindowBackgroundMode = when {
    imageHasAlpha == null -> if (transparent) WindowBackgroundMode.Transparent else WindowBackgroundMode.Color
    transparent || !imageHasAlpha -> WindowBackgroundMode.Image
    else -> WindowBackgroundMode.ImageOnColor
}

@Composable
internal fun windowBackgroundColor(): Color {
    val background = when (LegadoTheme.composeEngine) {
        ComposeEngine.Miuix -> MiuixTheme.colorScheme.surface
        ComposeEngine.Oxygen, ComposeEngine.Material, ComposeEngine.Mochi, ComposeEngine.Coui ->
            LegadoTheme.colorScheme.background
    }
    return if (background.alpha < 1f) {
        rememberOpaqueColorScheme().background.copy(alpha = 1f)
    } else {
        background
    }
}

internal fun resolveComposeAppDarkTheme(
    configuration: AppUiConfiguration,
    latestSystemDarkTheme: Boolean?,
): Boolean = configuration
    .copy(isSystemDarkTheme = latestSystemDarkTheme ?: configuration.isSystemDarkTheme)
    .isDarkTheme
