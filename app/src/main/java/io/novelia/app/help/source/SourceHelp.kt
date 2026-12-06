package io.novelia.app.help.source

import io.novelia.app.data.appDb
import io.novelia.app.data.entities.HttpTTS

object SourceHelp {
    fun getSource(key: String?): HttpTTS? {
        val id = key?.takeIf { it.startsWith("httpTts:") }
            ?.removePrefix("httpTts:")?.toLongOrNull() ?: return null
        return appDb.httpTTSDao.get(id)
    }
}
