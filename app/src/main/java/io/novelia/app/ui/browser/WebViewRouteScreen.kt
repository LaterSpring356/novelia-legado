package io.novelia.app.ui.browser

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.net.http.SslError
import android.view.View
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import io.novelia.app.R
import io.novelia.app.constant.AppConst
import io.novelia.app.help.config.AppConfig
import io.novelia.app.help.http.CookieManager as AppCookieManager
import io.novelia.app.help.http.CookieStore
import io.novelia.app.help.source.SourceVerificationHelp
import io.novelia.app.lib.dialogs.SelectItem
import io.novelia.app.lib.dialogs.selector
import io.novelia.app.model.Download
import io.novelia.app.ui.rss.read.VisibleWebView
import io.novelia.app.ui.widget.components.AppScaffold
import io.novelia.app.ui.widget.components.progressIndicator.AppLinearProgressIndicator
import io.novelia.app.ui.widget.components.topbar.GlassTopAppBar
import io.novelia.app.ui.widget.components.topbar.TopBarActionButton
import io.novelia.app.ui.widget.components.topbar.TopBarNavigationButton
import io.novelia.app.utils.keepScreenOn
import io.novelia.app.utils.openNoveliaLink
import io.novelia.app.utils.openUrlInOtherApp
import io.novelia.app.utils.sendToClip
import io.novelia.app.utils.setDarkeningAllowed
import io.novelia.app.utils.toggleSystemBar
import kotlinx.coroutines.launch
import java.net.URLDecoder

/**
 * WebView Compose 屏（上游 4a1a5727a 行为移植）。
 *
 * 与上游差异（fork wins ties，记录于 plans/compose-gap-port-plan-2026-09-19.md M1）：
 * - 宿主保留 WebViewActivity 组件壳（Intent 契约不变，SourceVerificationHelp /
 *   ReadBookEffect.OpenWebView 两个全局拉起方零改动），不收进 MainNav3 栈。
 * - 保留 fork 侧 View 版独有能力：下载监听、长按存图、Novelia 深链拦截、外部 scheme
 *   跳转确认、禁用/删除源、动态标题、夜间暗化、VisibleWebView 保活。
 * - 不带上游 MainIntent.createWebViewIntent 的 html extra（上游自身亦未消费，死参数）。
 */
@SuppressLint("SetJavaScriptEnabled", "WebViewClientOnReceivedSslError")
@Composable
fun WebViewRouteScreen(
    activity: Activity,
    intent: Intent,
    viewModel: WebViewModel,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var ready by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var customView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var cloudflareChallenge by remember { mutableStateOf(false) }
    var pageTitle by remember { mutableStateOf<String?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    // fork 侧 View 版独有：菜单切换沉浸全屏（上游 Compose 版移除，按保真原则保留）
    var isFullScreen by remember { mutableStateOf(false) }

    LaunchedEffect(intent) {
        viewModel.initData(intent) { ready = true }
    }

    fun finishScreen() {
        if (viewModel.sourceVerificationEnable) {
            SourceVerificationHelp.checkResult(viewModel.sourceOrigin)
        }
        onFinish()
    }

    fun finishWithVerification() {
        val currentWebView = webView ?: return finishScreen()
        viewModel.saveVerificationResult(currentWebView, ::finishScreen)
    }

    fun jumpAppConfirm(url: Uri) {
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.jump_to_another_app),
                actionLabel = context.getString(R.string.confirm),
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                context.openUrlInOtherApp(url.toString())
            }
        }
    }

    fun toggleFullScreen() {
        isFullScreen = !isFullScreen
        activity.toggleSystemBar(!isFullScreen)
    }

    BackHandler {
        when {
            customView != null -> customViewCallback?.onCustomViewHidden()
            webView?.canGoBack() == true
                    && (webView?.copyBackForwardList()?.size ?: 0) > 1 -> webView?.goBack()
            isFullScreen -> toggleFullScreen()
            else -> finishScreen()
        }
    }

    AppScaffold(
        topBar = {
            GlassTopAppBar(
                title = pageTitle?.takeIf { it.isNotBlank() }
                    ?: intent.getStringExtra("title")
                    ?: context.getString(R.string.loading),
                navigationIcon = { TopBarNavigationButton(onClick = ::finishScreen) },
                actions = {
                    TopBarActionButton(
                        onClick = { webView?.reload() },
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.refresh),
                    )
                    if (viewModel.sourceVerificationEnable) {
                        TopBarActionButton(
                            onClick = ::finishWithVerification,
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.ok),
                        )
                    }
                    TopBarActionButton(
                        onClick = { showMenu = true },
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.more_menu),
                    )
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.open_in_browser)) },
                            onClick = {
                                showMenu = false
                                context.openUrlInOtherApp(viewModel.baseUrl)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.copy_url)) },
                            onClick = {
                                showMenu = false
                                context.sendToClip(viewModel.baseUrl)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.full_screen)) },
                            onClick = {
                                showMenu = false
                                toggleFullScreen()
                            },
                        )
                        if (viewModel.sourceVerificationEnable) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.ok)) },
                                onClick = {
                                    showMenu = false
                                    finishWithVerification()
                                },
                            )
                        }

                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { paddingValues ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (ready) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .let { mod ->
                            if (customView != null) mod.fillMaxWidth(0f) else mod
                        },
                    factory = { viewContext ->
                        VisibleWebView(viewContext).apply {
                            settings.apply {
                                setDarkeningAllowed(AppConfig.isNightTheme)
                                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                domStorageEnabled = true
                                allowContentAccess = true
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                builtInZoomControls = true
                                displayZoomControls = false
                                javaScriptEnabled = true
                                viewModel.headerMap[AppConst.UA_NAME]
                                    ?.let { userAgentString = it }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest
                                ): Boolean = shouldOverride(request.url)

                                @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    url: String
                                ): Boolean = shouldOverride(Uri.parse(url))

                                private fun shouldOverride(url: Uri): Boolean {
                                    if (context.openNoveliaLink(url.toString())) return true
                                    return when (url.scheme) {
                                        "http", "https" -> false
                                        // 在线导入入口已随 L1 裁剪移除，拦截并忽略
                                        "legado", "yuedu" -> true
                                        else -> {
                                            jumpAppConfirm(url)
                                            true
                                        }
                                    }
                                }

                                override fun onPageFinished(view: WebView, url: String) {
                                    CookieManager.getInstance().getCookie(url)?.let {
                                        CookieStore.setCookie(
                                            viewModel.sourceOrigin.ifBlank { url },
                                            it,
                                        )
                                    }
                                    pageTitle = view.title?.takeIf {
                                        it != url && it != view.url && it.isNotBlank()
                                    }
                                    if (viewModel.sourceVerificationEnable) view.evaluateJavascript(
                                        "!!window._cf_chl_opt"
                                    ) {
                                        if (it == "true") {
                                            cloudflareChallenge = true
                                        } else if (cloudflareChallenge) {
                                            finishWithVerification()
                                        }
                                    }
                                }

                                override fun onReceivedSslError(
                                    view: WebView?,
                                    handler: SslErrorHandler?,
                                    error: SslError?
                                ) {
                                    handler?.proceed()
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }

                                override fun onShowCustomView(
                                    view: View?,
                                    callback: CustomViewCallback?
                                ) {
                                    if (view == null) {
                                        callback?.onCustomViewHidden()
                                        return
                                    }
                                    customView = view
                                    customViewCallback = callback
                                    activity.keepScreenOn(true)
                                    activity.toggleSystemBar(false)
                                }

                                override fun onHideCustomView() {
                                    customView = null
                                    customViewCallback = null
                                    activity.keepScreenOn(false)
                                    activity.toggleSystemBar(true)
                                }
                            }
                            setOnLongClickListener {
                                val hitTestResult = hitTestResult
                                if (hitTestResult.type == WebView.HitTestResult.IMAGE_TYPE ||
                                    hitTestResult.type ==
                                    WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
                                ) {
                                    hitTestResult.extra?.let { webPic ->
                                        context.selector(
                                            arrayListOf(
                                                SelectItem(
                                                    context.getString(R.string.action_save),
                                                    "save",
                                                ),
                                            )
                                        ) { _, item, _ ->
                                            if (item.value == "save") {
                                                viewModel.saveImage(webPic)
                                            }
                                        }
                                    }
                                }
                                false
                            }
                            setDownloadListener { downloadUrl, _, contentDisposition, _, _ ->
                                val fileName = URLDecoder.decode(
                                    URLUtil.guessFileName(downloadUrl, contentDisposition, null),
                                    "UTF-8",
                                )
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = fileName,
                                        actionLabel = context.getString(R.string.action_download),
                                        duration = SnackbarDuration.Long,
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        Download.start(context, downloadUrl, fileName)
                                    }
                                }
                            }
                            AppCookieManager.applyToWebView(viewModel.baseUrl)
                            val html = viewModel.html
                            if (html.isNullOrEmpty()) loadUrl(
                                viewModel.baseUrl,
                                viewModel.headerMap
                            ) else loadDataWithBaseURL(
                                viewModel.baseUrl,
                                html,
                                "text/html",
                                "utf-8",
                                viewModel.baseUrl
                            )
                            webView = this
                        }
                    },
                )
            }
            // 视频全屏等自定义视图：盖满整屏，正文 WebView 同时收成零宽
            customView?.let { fullView ->
                Box(Modifier.fillMaxSize()) {
                    AndroidView(
                        factory = { fullView },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            if (ready && progress in 0..99) {
                AppLinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { webView?.destroy() }
    }
}
