package io.novelia.app.ui.config.backupConfig

import io.novelia.app.constant.PreferKey
import io.novelia.app.ui.config.prefDelegate

object BackupConfig {

    var onlyLatestBackup by prefDelegate(
        PreferKey.onlyLatestBackup,
        true
    )

    var backupPath by prefDelegate<String?>(
        PreferKey.backupPath,
        null
    )

}
