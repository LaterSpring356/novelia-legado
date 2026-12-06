package io.novelia.app.ui.association

import android.app.Application
import android.net.Uri
import androidx.lifecycle.MutableLiveData
import io.novelia.app.R
import io.novelia.app.base.BaseViewModel
import io.novelia.app.utils.contains
import io.novelia.app.utils.inputStream
import io.novelia.app.utils.jsonPath
import io.novelia.app.utils.readText

abstract class BaseAssociationViewModel(application: Application) : BaseViewModel(application) {

    val successLive = MutableLiveData<Pair<String, String>>()
    val errorLive = MutableLiveData<String>()

    fun importJson(uri: Uri) {
        val map = uri.inputStream(context).getOrThrow().use {
            jsonPath.parse(it).read<Map<String, *>>("$[0]")
        } ?: uri.inputStream(context).getOrThrow().use {
            jsonPath.parse(it).read("$")
        }
        when {
            map.containsKey("bookSourceUrl") ->
                successLive.postValue("bookSource" to uri.toString())

            map.containsKey("pattern") ->
                successLive.postValue("replaceRule" to uri.toString())

            map.containsKey("themeName") ->
                successLive.postValue("theme" to uri.toString())

            map.containsKey("showRule") ->
                successLive.postValue("dictRule" to uri.toString())

            map.containsKey("name") && map.containsKey("rule") ->
                successLive.postValue("txtRule" to uri.toString())

            map.containsKey("name") && map.containsKey("url") ->
                successLive.postValue("httpTts" to uri.toString())

            else -> errorLive.postValue(context.getString(R.string.wrong_format))
        }
    }

}
