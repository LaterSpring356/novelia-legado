package io.novelia.app.base

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.util.AttributeSet
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.window.OnBackInvokedDispatcher
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.scale
import androidx.core.view.WindowCompat
import androidx.viewbinding.ViewBinding
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import io.novelia.app.R
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.EventBus
import io.novelia.app.constant.PreferKey
import io.novelia.app.constant.Theme
import io.novelia.app.domain.gateway.AppUiConfigurationGateway
import io.novelia.app.help.config.AppConfig
import io.novelia.app.help.config.ThemeConfigStore
import io.novelia.app.lib.theme.primaryColor
import io.novelia.app.utils.applyOpenTint
import io.novelia.app.utils.applyTint
import io.novelia.app.utils.disableAutoFill
import io.novelia.app.utils.fullScreen
import io.novelia.app.utils.getPrefString
import io.novelia.app.utils.hideSoftInput
import io.novelia.app.utils.isNightMode
import io.novelia.app.utils.observeEvent
import io.novelia.app.utils.setStatusBarColorAuto
import io.novelia.app.utils.sysConfiguration
import io.novelia.app.utils.themeColor
import io.novelia.app.utils.toastOnUi
import io.novelia.app.utils.windowSize
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File


abstract class BaseActivity<VB : ViewBinding>(
    val fullScreen: Boolean = true,
    private val toolBarTheme: Theme = Theme.Auto,
    private val transparent: Boolean = false,
    private val imageBg: Boolean = true
) : AppCompatActivity(), KoinComponent {

    private val appUiConfigurationGateway by inject<AppUiConfigurationGateway>()

    protected abstract val binding: VB

    val isInMultiWindow: Boolean
        @SuppressLint("ObsoleteSdkInt")
        get() {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                isInMultiWindowMode
            } else {
                false
            }
        }


    override fun onCreateView(
        parent: View?,
        name: String,
        context: Context,
        attrs: AttributeSet
    ): View? {
//        if (AppConst.menuViewNames.contains(name) && parent?.parent is FrameLayout) {
//            (parent.parent as View).setBackgroundColor(backgroundColor)
//        }
        return super.onCreateView(parent, name, context, attrs)
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        initTheme()
        window.decorView.disableAutoFill()
        AppContextWrapper.applyLocaleAndFont(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val enable = !AppConfig.isPredictiveBackEnabled
            if (enable) {
                onBackInvokedDispatcher.registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT
                ) {
                    onBackPressedDispatcher.onBackPressed()
                }
            } else {
                //不注册才是启用
            }
        }

        super.onCreate(savedInstanceState)
        appUiConfigurationGateway.synchronizeSystemDarkTheme(sysConfiguration.isNightMode)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.S)
            enableEdgeToEdge()
        else{
            setupSystemBar()
        }
        //setupSystemBar()
        setContentView(binding.root)
        upBackgroundImage()
        //?.onMultiWindowModeChanged(isInMultiWindowMode, fullScreen)


        observeLiveBus()
        //onActivityCreated(savedInstanceState)
    }

    override fun onStart() {
        appUiConfigurationGateway.synchronizeSystemDarkTheme(sysConfiguration.isNightMode)
        super.onStart()
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)

//        findViewById<TitleBar>(R.id.title_bar)
//            ?.onMultiWindowModeChanged(isInMultiWindowMode, fullScreen)
        //setupSystemBar()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        appUiConfigurationGateway.synchronizeSystemDarkTheme(sysConfiguration.isNightMode)
        super.onConfigurationChanged(newConfig)
        // 窗口尺寸变化会重置 resources 配置里的字体缩放，需要重新应用。
        AppContextWrapper.applyFont(this)
    }

    open fun setupSystemBar() {
        if (fullScreen && !isInMultiWindow) {
            fullScreen()
        }
        setStatusBarColorAuto(
            themeColor(com.google.android.material.R.attr.colorSurface),
            true,
            fullScreen
        )
        val isDarkTheme = AppConfig.isNightTheme
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !isDarkTheme
    }

//    override fun onConfigurationChanged(newConfig: Configuration) {
//        super.onConfigurationChanged(newConfig)
//        //findViewById<TitleBar>(R.id.title_bar)
//        //Log.d("Config", "uiMode = ${newConfig.uiMode}")
//            //?.onMultiWindowModeChanged(isInMultiWindow, fullScreen)
//        //setupSystemBar()
//    }



    final override fun onCreateOptionsMenu(menu: Menu): Boolean {
        val bool = onCompatCreateOptionsMenu(menu)
        menu.applyTint(this, toolBarTheme)
        return bool
    }

    override fun onMenuOpened(featureId: Int, menu: Menu): Boolean {
        menu.applyOpenTint(this)
        return super.onMenuOpened(featureId, menu)
    }

    open fun onCompatCreateOptionsMenu(menu: Menu) = super.onCreateOptionsMenu(menu)

    final override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            supportFinishAfterTransition()
            return true
        }
        return onCompatOptionsItemSelected(item)
    }

    open fun onCompatOptionsItemSelected(item: MenuItem) = super.onOptionsItemSelected(item)

    open fun initTheme() {
        when (getPrefString("app_theme", "0")) {
            "0" -> {
                DynamicColors.applyToActivitiesIfAvailable(application)
            }
            "1" -> setTheme(R.style.Theme_Base_GR)
            "2" -> setTheme(R.style.Theme_Base_Lemon)
            "3" -> setTheme(R.style.Theme_Base_WH)
            "4" -> setTheme(R.style.Theme_Base_Elink)
            "5" -> setTheme(R.style.Theme_Base_Sora)
            "6" -> setTheme(R.style.Theme_Base_August)
            "7" -> setTheme(R.style.Theme_Base_Carlotta)
            "8" -> setTheme(R.style.Theme_Base_Koharu)
            "9" -> setTheme(R.style.Theme_Base_Yuuka)
            "10" -> setTheme(R.style.Theme_Base_Phoebe)
            "11" -> setTheme(R.style.Theme_Base_Mujika)
            "12" -> {
                if (AppConfig.customMode == "accent")
                    setTheme(R.style.ThemeOverlay_WhiteBackground)

                val colorImagePath = getPrefString(PreferKey.colorImage)
                if (!colorImagePath.isNullOrBlank()) {
                    val file = File(colorImagePath)
                    if (file.exists()) {
                        val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                        if (bitmap != null) {
                            val colorAccuracy = true
                            val targetWidth = if (colorAccuracy) (bitmap.width / 4).coerceAtMost(256) else 16
                            val targetHeight = if (colorAccuracy) (bitmap.height / 4).coerceAtMost(256) else 16
                            val scaledBitmap = bitmap.scale(targetWidth, targetHeight, false)

                            val options = DynamicColorsOptions.Builder()
                                .setContentBasedSource(scaledBitmap)
                                .build()

                            DynamicColors.applyToActivitiesIfAvailable(application, options)
                            bitmap.recycle()
                        }
                    }
                }else{
                    DynamicColors.applyToActivitiesIfAvailable(
                        application,
                        DynamicColorsOptions.Builder()
                            .setContentBasedSource(application.primaryColor)
                            .build()
                    )
                }
            }

            "13" -> setTheme(R.style.AppTheme_Transparent)
        }

        if (AppConfig.pureBlack)
            setTheme(R.style.ThemeOverlay_PureBlack)
    }

    open fun upBackgroundImage() {
        if (imageBg) {
            try {
                ThemeConfigStore.getBgImage(this, windowManager.windowSize)?.let {
                    window.decorView.background = it.toDrawable(resources)
                }
            } catch (e: OutOfMemoryError) {
                toastOnUi(R.string.ui_msg_background_too_large)
            } catch (e: Exception) {
                AppLog.put("加载背景出错\n${e.localizedMessage}", e)
            }
        }
    }

    open fun observeLiveBus() {
        observeEvent<String>(EventBus.RECREATE) {
            recreate()
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        return try {
            super.dispatchTouchEvent(ev)
        } catch (e: IllegalArgumentException) {
            e.printStackTrace()
            false
        }
    }

    override fun finish() {
        currentFocus?.hideSoftInput()
        super.finish()
    }
}

