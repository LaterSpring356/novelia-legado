package io.novelia.app.data.repository

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import io.novelia.app.data.dao.HttpTTSDao
import io.novelia.app.lib.dialogs.SelectItem
import io.novelia.app.utils.GSON
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

data class ReadAloudEngine(val value: String?, val name: String, val http: Boolean = false)

class ReadAloudEngineRepository(private val context: Context, private val httpTtsDao: HttpTTSDao) {
    @Suppress("DEPRECATION")
    val engines = combine(
        flow {
            val manager = context.packageManager
            emit(manager.queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)
                .map { service ->
                    val label = service.loadLabel(manager).toString()
                    ReadAloudEngine(GSON.toJson(SelectItem(label, service.serviceInfo.packageName)), label)
                }.distinctBy { it.value })
        },
        httpTtsDao.flowAll(),
    ) { system, http ->
        system + http.map { ReadAloudEngine(it.id.toString(), it.name, http = true) }
    }.flowOn(Dispatchers.IO)
}
