package io.novelia.app.model

import android.content.Context
import io.novelia.app.constant.IntentAction
import io.novelia.app.service.DownloadService
import io.novelia.app.utils.startService

object Download {

    fun start(context: Context, url: String, fileName: String) {
        context.startService<DownloadService> {
            action = IntentAction.start
            putExtra("url", url)
            putExtra("fileName", fileName)
        }
    }

}
