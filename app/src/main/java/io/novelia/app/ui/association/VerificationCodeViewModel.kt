package io.novelia.app.ui.association

import android.app.Application
import android.os.Bundle
import io.novelia.app.base.BaseViewModel

class VerificationCodeViewModel(app: Application): BaseViewModel(app) {

    var sourceOrigin = ""
    var sourceName = ""

    fun initData(arguments: Bundle) {
        sourceName = arguments.getString("sourceName") ?: ""
        sourceOrigin = arguments.getString("sourceOrigin") ?: ""
    }

}

