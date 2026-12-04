package io.novelia.app.base

import android.content.res.Configuration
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.novelia.app.constant.EventBus
import io.novelia.app.constant.Theme
import io.novelia.app.help.config.AppConfig
import io.novelia.app.help.config.ThemeConfigStore
import io.novelia.app.ui.book.read.eyeProtectionColorFilter
import io.novelia.app.ui.book.read.rememberEyeProtectionActive
import io.novelia.app.ui.config.themeConfig.ThemeConfig
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.ui.theme.AppTheme
import io.novelia.app.ui.theme.LegadoTheme
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import io.novelia.app.utils.disableAutoFill
import io.novelia.app.utils.fullScreen
import io.novelia.app.utils.observeEvent
import io.novelia.app.utils.setStatusBarColorAuto
import io.novelia.app.utils.themeColor
import io.novelia.app.utils.toggleSystemBar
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

    @Composable
    protected abstract fun Content()

    override fun onCreate(savedInstanceState: Bundle?) {
        window.decorView.disableAutoFill()
        AppContextWrapper.applyLocaleAndFont(this)

        super.onCreate(savedInstanceState)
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
            AppTheme(configuration = uiConfiguration) {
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

    override fun onConfigurationChanged(newConfig: Configuration) {
        // manifest 声明 uiMode 后深浅色切换不再 recreate，需先把新的系统深浅
        // 同步进 AppUiConfiguration，让 Compose 树即时换色。
        appUiConfigurationGateway.synchronizeSystemDarkTheme(
            (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        )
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

    open fun setupSystemBar() {
        WindowCompat.setDecorFitsSystemWindows(window, false)

        if (fullScreen) fullScreen()

        setStatusBarColorAuto(
            themeColor(com.google.android.material.R.attr.colorSurface),
            true,
            fullScreen
        )

        toggleSystemBar(AppConfig.showStatusBar)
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

    open fun upBackgroundImage() {
        val metrics = windowManager.windowSize
        val fingerprint = ThemeConfigStore.getBgImageFingerprint(metrics) ?: return
        lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching { ThemeConfigStore.getBgImage(this@BaseComposeActivity, metrics) }
                    .getOrNull()
            }
            if (bitmap == null) return@launch
            if (
                !isFinishing &&
                !isDestroyed &&
                ThemeConfigStore.getBgImageFingerprint(metrics) == fingerprint
            ) {
                window.setBackgroundDrawable(bitmap.toDrawable(resources))
            } else {
                bitmap.recycle()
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

