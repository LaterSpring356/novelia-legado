package io.novelia.app.ui.main

internal enum class MultiPaneMode(val value: String) {
    Auto("auto"),
    Landscape("landscape"),
    Always("always"),
    Off("off");

    companion object {
        fun parse(raw: String?): MultiPaneMode =
            entries.firstOrNull { it.value == raw } ?: Auto
    }
}

/**
 * `tabletInterface` only owns single-pane navigation. A List-Detail pane forces the rail
 * independently, so `off` does not create an impossible "split without sidebar" state.
 */
internal fun resolveUseRail(
    tabletInterface: String,
    windowWidthDp: Float,
    windowHeightDp: Float,
    navigationRailWidth: Float = 96f,
): Boolean {
    val minimumWidth = MainPaneMinWidth + navigationRailWidth
    if (windowWidthDp < minimumWidth || windowHeightDp < 480f) return false
    val landscape = windowWidthDp > windowHeightDp
    return when (tabletInterface) {
        "always" -> true
        "landscape" -> landscape
        "auto" -> windowWidthDp >= 600f
        else -> false
    }
}

internal fun resolveMultiPaneEnabled(
    multiPaneMode: String,
    windowWidthDp: Float,
    windowHeightDp: Float,
): Boolean = when (MultiPaneMode.parse(multiPaneMode)) {
    MultiPaneMode.Auto -> windowWidthDp >= 840f
    MultiPaneMode.Landscape -> windowWidthDp > windowHeightDp && windowWidthDp >= 840f
    MultiPaneMode.Always -> windowWidthDp >= 744f
    MultiPaneMode.Off -> false
}
