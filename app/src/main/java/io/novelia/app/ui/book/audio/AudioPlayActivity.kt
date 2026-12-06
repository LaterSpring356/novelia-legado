package io.novelia.app.ui.book.audio

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.material.transition.platform.MaterialContainerTransform
import com.google.android.material.transition.platform.MaterialContainerTransformSharedElementCallback
import io.novelia.app.base.BaseComposeActivity
import io.novelia.app.constant.Status
import io.novelia.app.model.AudioPlay
import io.novelia.app.service.AudioPlayService
import io.novelia.app.ui.main.MainActivity
import io.novelia.app.utils.sendToClip
import io.novelia.app.utils.toastOnUi
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * 听书 Compose 壳（上游 b68e0aeb3 重写，fork 保留独立 Activity 宿主）。
 * 组件名与 Intent 契约不变（bookUrl/inBookshelf/transitionName），
 * 拉起方（详情页/媒体键/通知栏）零改动。
 */
class AudioPlayActivity : BaseComposeActivity(), AudioPlay.CallBack {

    val viewModel: AudioPlayViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        setEnterSharedElementCallback(MaterialContainerTransformSharedElementCallback())
        setExitSharedElementCallback(MaterialContainerTransformSharedElementCallback())
        val transform = MaterialContainerTransform().apply {
            addTarget(window.decorView)
            scrimColor = Color.TRANSPARENT
        }
        window.sharedElementEnterTransition = transform
        window.sharedElementReturnTransition = transform
        window.decorView.transitionName = intent.getStringExtra("transitionName")
        super.onCreate(savedInstanceState)
        // 系统返回不拦：与上游一致——手势返回走系统预测性返回动画直接离开（后台播放继续），
        // END_READ 会话结束回调只由界面返回按钮 / AudioPlayEffect.Finish 经 finishWithCallBook 触发。
    }

    @Composable
    override fun Content() {
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        HandleAudioPlayEffects(viewModel)
        AudioPlayScreenContent(
            state = uiState,
            onIntent = viewModel::onIntent,
            onBack = ::finishWithCallBook,
        )
    }

    @Composable
    private fun HandleAudioPlayEffects(viewModel: AudioPlayViewModel) {
        val context = LocalContext.current
        LaunchedEffect(viewModel) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    AudioPlayEffect.Finish -> finishWithCallBook()
                    is AudioPlayEffect.ShowToast -> context.toastOnUi(effect.message)

                    AudioPlayEffect.CopyPlayUrl -> sendToClip(AudioPlayService.url)
                    is AudioPlayEffect.OpenBookReader -> {
                        startActivity(
                            MainActivity.createReadBookIntent(
                                this@AudioPlayActivity,
                                effect.bookUrl
                            )
                        )
                        finish()
                    }
                }
            }
        }
    }

    private fun finishWithCallBook() {

        supportFinishAfterTransition()
    }

    // ── AudioPlay.CallBack ─────────────────────────────────────────────
    // 加载态/歌词行位置由 Compose 状态流驱动；歌词文本变化触发重新快照。
    // 上游由 MainActivity 把该回调转发给 ViewModel；本仓保留独立 Activity 宿主，
    // 这里必须自己转发，否则解析音频地址/缓冲期间播放键永远不显示加载态。
    override fun upLoading(loading: Boolean) {
        viewModel.onLoadingChanged(loading)
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun upLyric(lyric: String?) {
        viewModel.onLyricChanged()
    }

    override fun upLyricP(position: Int) {}

    override fun onStart() {
        super.onStart()
        AudioPlay.register(this)
        viewModel.init(
            intent.getStringExtra("bookUrl").orEmpty(),
            intent.getBooleanExtra("inBookshelf", true)
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        if (AudioPlay.status != Status.PLAY) {
            AudioPlay.stop()
        }
        AudioPlay.unregister(this)
    }
}
