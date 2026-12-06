package io.novelia.app.ui.association

import android.app.Application
import android.util.Base64
import androidx.core.net.toUri
import androidx.lifecycle.MutableLiveData
import io.novelia.app.R
import io.novelia.app.base.BaseViewModel
import io.novelia.app.constant.AppConst
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.AppPattern
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.HttpTTS
import io.novelia.app.exception.NoStackTraceException
import io.novelia.app.help.http.decompressed
import io.novelia.app.help.http.newCallResponseBody
import io.novelia.app.help.http.okHttpClient
import io.novelia.app.help.http.text
import io.novelia.app.utils.isAbsUrl
import io.novelia.app.utils.isDataUrl
import io.novelia.app.utils.isJsonArray
import io.novelia.app.utils.isJsonObject
import io.novelia.app.utils.isUri
import io.novelia.app.utils.readText
import splitties.init.appCtx

class ImportHttpTtsViewModel(app: Application) : BaseViewModel(app) {

    val errorLiveData = MutableLiveData<String>()
    val successLiveData = MutableLiveData<Int>()

    val allSources = arrayListOf<HttpTTS>()
    val checkSources = arrayListOf<HttpTTS?>()
    val selectStatus = arrayListOf<Boolean>()

    val isSelectAll: Boolean
        get() {
            selectStatus.forEach {
                if (!it) {
                    return false
                }
            }
            return true
        }

    val selectCount: Int
        get() {
            var count = 0
            selectStatus.forEach {
                if (it) {
                    count++
                }
            }
            return count
        }

    fun importSelect(finally: () -> Unit) {
        execute {
            val selectSource = arrayListOf<HttpTTS>()
            selectStatus.forEachIndexed { index, b ->
                if (b) {
                    selectSource.add(allSources[index])
                }
            }
            appDb.httpTTSDao.insert(*selectSource.toTypedArray())
        }.onFinally {
            finally.invoke()
        }
    }

    fun importSource(text: String) {
        execute {
            importSourceAwait(text.trim())
        }.onError {
            errorLiveData.postValue("ImportError:${it.localizedMessage}")
            AppLog.put("ImportError:${it.localizedMessage}", it)
        }.onSuccess {
            comparisonSource()
        }
    }

    private suspend fun importSourceAwait(text: String) {
        when {
            text.isJsonObject() -> {
                HttpTTS.fromJson(text).getOrThrow().let {
                    allSources.add(it)
                }
            }
            text.isJsonArray() -> HttpTTS.fromJsonArray(text).getOrThrow().let { items ->
                allSources.addAll(items)
            }
            text.isDataUrl() -> {
                val data = AppPattern.dataUriRegex.find(text)?.groupValues?.getOrNull(1)
                    ?: throw NoStackTraceException(context.getString(R.string.wrong_format))
                importSourceAwait(Base64.decode(data, Base64.DEFAULT).toString(Charsets.UTF_8))
            }
            text.isAbsUrl() -> {
                importSourceUrl(text)
            }
            text.isUri() -> {
                importSourceAwait(text.toUri().readText(appCtx))
            }
            else -> throw NoStackTraceException(context.getString(R.string.wrong_format))
        }
    }

    private suspend fun importSourceUrl(url: String) {
        okHttpClient.newCallResponseBody {
            if (url.endsWith("#requestWithoutUA")) {
                url(url.substringBeforeLast("#requestWithoutUA"))
                header(AppConst.UA_NAME, "null")
            } else {
                url(url)
            }
        }.decompressed().text().let {
            importSourceAwait(it)
        }
    }

    private fun comparisonSource() {
        execute {
            allSources.forEach {
                val source = appDb.httpTTSDao.get(it.id)
                checkSources.add(source)
                selectStatus.add(source == null || source.lastUpdateTime < it.lastUpdateTime)
            }
            successLiveData.postValue(allSources.size)
        }
    }

}

