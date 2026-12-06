package io.novelia.app.feature.reader.core.style

/**
 * Resolves the opaque canvas base color used behind page transitions.
 *
 * A plain color background takes priority. Image backgrounds fall back to their sampled mean
 * color, then to the caller-provided theme fallback. The returned color must stay opaque so a
 * missing adjacent page can never expose the host window's white background.
 */
internal fun resolveReaderCanvasBackgroundArgb(
    backgroundType: Int,
    backgroundValue: String,
    meanColorArgb: Int,
    fallbackArgb: Int,
): Int {
    if (backgroundType == 0) {
        parseOpaqueColorArgb(backgroundValue)?.let { return it }
    }
    return (meanColorArgb.takeIf { it != 0 } ?: fallbackArgb) or 0xFF000000.toInt()
}

private fun parseOpaqueColorArgb(value: String): Int? {
    val hex = value.trim().removePrefix("#")
    return when (hex.length) {
        6 -> hex.toLongOrNull(16)
            ?.let { (0xFF000000L or it).toInt() }

        8 -> hex.toLongOrNull(16)
            ?.let { (0xFF000000L or (it and 0xFFFFFFL)).toInt() }
        else -> null
    }
}
