// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.feature.reader.host

import io.novelia.app.feature.reader.core.model.ReaderPadding
import io.novelia.app.feature.reader.core.settings.ReaderSettingsSnapshot
import io.novelia.app.ui.book.read.ReaderLayoutMode
import io.novelia.performance.PreloadPolicy

/**
 * Owner for one Canvas pagination engine lifetime. The composable only consumes this session;
 * replacement is driven by the reader controller when book/viewport/preload identity changes.
 */
class ComposeReaderSession internal constructor(
    internal val engine: ComposeReaderEngine,
    val bookUrl: String,
    val widthPx: Int,
    val heightPx: Int,
    val contentPadding: ReaderPadding,
    val layoutMode: ReaderLayoutMode,
    val preloadPolicy: PreloadPolicy,
) {
    /** Always exposes the snapshot currently used by the pagination engine. */
    val settings: ReaderSettingsSnapshot get() = engine.settings
}