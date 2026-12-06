package io.novelia.app.ui.rss.read

import android.webkit.JavascriptInterface
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.novelia.app.R
import io.novelia.app.data.entities.BaseSource
import io.novelia.app.help.JsExtensions
import io.novelia.app.model.analyzeRule.AnalyzeRule
import io.novelia.app.ui.book.search.SearchActivity
import io.novelia.app.ui.main.MainIntent
import io.novelia.app.ui.widget.dialog.PhotoDialog
import io.novelia.app.utils.showDialogFragment
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference

@Suppress("unused")
open class RssJsExtensions(activity: AppCompatActivity?, source: BaseSource?) : JsExtensions {

    val activityRef: WeakReference<AppCompatActivity> = WeakReference(activity)
    val sourceRef: WeakReference<BaseSource?> = WeakReference(source)

    override fun getSource(): BaseSource? {
        return sourceRef.get()
    }

    override fun getTag(): String? {
        return getSource()?.getTag()
    }

    @JavascriptInterface
    fun put(key: String, value: String): String {
        getSource()?.put(key, value)
        return value
    }

    @JavascriptInterface
    fun get(key: String): String {
        return getSource()?.get(key) ?: ""
    }

    @JavascriptInterface
    fun searchBook(key: String) {
        activityRef.get()?.let {
            SearchActivity.start(it, key)
        }
    }

    fun showPhoto(src: String) {
        activityRef.get()?.showDialogFragment(PhotoDialog(src, getSource()?.getKey()))
    }

    @JvmOverloads
    fun getStringList(rule: String?, mContent: Any? = null, isUrl: Boolean = false): List<String>? {
        return AnalyzeRule(null, source = getSource()).getStringList(rule, mContent, isUrl)
    }

    @JvmOverloads
    fun getString(ruleStr: String?, mContent: Any? = null, isUrl: Boolean = false): String {
        return AnalyzeRule(null, source = getSource()).getString(ruleStr, mContent, isUrl)
    }

    @JavascriptInterface
    @JvmOverloads
    open fun open(name: String, url: String? = null, title: String? = null, origin: String? = null) {
        val activity = activityRef.get() ?: return
        activity.lifecycleScope.launch(IO) {
            val source = getSource() ?: return@launch
            when (name) {
                "login" -> {
                    val tts = source as? io.novelia.app.data.entities.HttpTTS ?: return@launch
                    if (tts.loginUrl.isNullOrBlank()) return@launch
                    withContext(Main) {
                        activity.startActivity(
                            MainIntent.createSourceLoginIntent(
                                context = activity,
                                sourceKey = tts.id.toString(),
                            )
                        )
                    }
                }

                "search" -> {
                    title?.let {
                        withContext(Main) {
                            searchBook(it)
                        }
                    }
                }

            }
        }
    }

}

