package io.novelia.app.ui.config.importBookConfig

import io.novelia.app.constant.PreferKey
import io.novelia.app.ui.config.prefDelegate

object ImportBookConfig {

    var importBookPath by prefDelegate(
        PreferKey.importBookPath,
        null as String?
    )

    var bookImportFileName by prefDelegate(
        PreferKey.bookImportFileName,
        null as String?
    )

    var localBookImportSort by prefDelegate(
        PreferKey.localBookImportSort,
        0
    )
}

