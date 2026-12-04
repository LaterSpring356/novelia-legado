package io.novelia.app.ui.config.labConfig

import io.novelia.app.constant.PreferKey
import io.novelia.app.ui.config.prefDelegate

object LabConfig {

    var labEnabled by prefDelegate(
        PreferKey.labEnabled,
        false
    )

    var eInkDisplay by prefDelegate(
        PreferKey.labEInkDisplay,
        false
    )

    var eyeProtection by prefDelegate(
        PreferKey.labEyeProtection,
        false
    )

}

