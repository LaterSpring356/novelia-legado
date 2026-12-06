package io.novelia.app.ui.browser

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import io.novelia.app.base.BaseComposeActivity

/**
 * 内置浏览器壳（上游 4a1a5727a Compose 化，宿主按 fork 惯例保留独立 Activity）。
 * 组件名与 Intent 契约不变：SourceVerificationHelp.startBrowser 与
 * ReadBookEffect.OpenWebView 等拉起方零改动。
 */
class WebViewActivity : BaseComposeActivity() {

    @Composable
    override fun Content() {
        val viewModel: WebViewModel = viewModel()
        WebViewRouteScreen(
            activity = this,
            intent = intent ?: Intent(),
            viewModel = viewModel,
            onFinish = { finish() },
        )
    }

}
