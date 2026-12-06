package io.novelia.app.ui.book.search

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.compose.runtime.Composable
import io.novelia.app.R
import io.novelia.app.base.BaseComposeActivity
import io.novelia.app.ui.main.MainActivity
import io.novelia.app.utils.startActivity
import io.novelia.app.utils.toastOnUi
import org.koin.androidx.viewmodel.ext.android.viewModel

class SearchActivity : BaseComposeActivity() {

    private val viewModel by viewModel<SearchViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            dispatchInit(intent)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchInit(intent)
    }

    @Composable
    override fun Content() {
        SearchScreen(
            viewModel = viewModel,
            onBack = { finish() },
            onRequireLogin = { toastOnUi(R.string.ui_msg_sign_in_required) },
            onOpenBookInfo = { name, author, bookUrl, origin, coverPath, _ ->
                startActivity(
                    MainActivity.createBookInfoIntent(
                        context = this,
                        name = name,
                        author = author,
                        bookUrl = bookUrl,
                        origin = origin,
                        coverPath = coverPath
                    )
                )
            },
        )
    }

    private fun dispatchInit(intent: Intent?) {
        viewModel.onIntent(
            SearchIntent.Initialize(
                io.novelia.app.ui.main.MainRouteSearch(
                    key = intent?.getStringExtra("key"),
                )
            )
        )
    }

    companion object {
        fun start(context: Context, key: String?) {
            context.startActivity<SearchActivity> {
                putExtra("key", key)
            }
        }
    }
}
