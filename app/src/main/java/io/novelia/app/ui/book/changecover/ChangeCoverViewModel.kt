package io.novelia.app.ui.book.changecover

import android.app.Application
import android.os.Bundle
import io.novelia.app.R
import io.novelia.app.base.BaseViewModel
import io.novelia.app.constant.AppPattern
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.SearchBook
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.ExperimentalCoroutinesApi

class ChangeCoverViewModel(application: Application) : BaseViewModel(application) {
    private val query = MutableStateFlow("" to "")

    @OptIn(ExperimentalCoroutinesApi::class)
    val dataFlow = query.flatMapLatest { (name, author) ->
        flow {
            val default = SearchBook(
                originName = context.getString(R.string.default_cover),
                name = name,
                author = author,
                coverUrl = "use_default_cover")
            emit(listOf(default) + appDb.searchBookDao.getHasCover(name, author))
        }
    }.flowOn(IO)

    fun initData(arguments: Bundle?) {
        initData(arguments?.getString("name").orEmpty(), arguments?.getString("author").orEmpty())
    }

    fun initData(name: String, author: String) {
        query.value = name to author.replace(AppPattern.authorRegex, "")
    }
}
