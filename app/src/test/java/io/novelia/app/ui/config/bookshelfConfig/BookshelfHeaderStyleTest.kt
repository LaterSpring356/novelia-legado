// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.config.bookshelfConfig

import org.junit.Assert.assertEquals
import org.junit.Test

class BookshelfHeaderStyleTest {

    @Test
    fun fromStorageParsesKnownValuesAndFallsBackToHidden() {
        assertEquals(BookshelfHeaderStyle.Hidden, BookshelfHeaderStyle.fromStorage("hidden"))
        assertEquals(BookshelfHeaderStyle.Dimensional, BookshelfHeaderStyle.fromStorage("dimensional"))
        assertEquals(BookshelfHeaderStyle.Diagonal, BookshelfHeaderStyle.fromStorage("diagonal"))
        assertEquals(BookshelfHeaderStyle.Hidden, BookshelfHeaderStyle.fromStorage("unknown"))
        assertEquals(BookshelfHeaderStyle.Hidden, BookshelfHeaderStyle.fromStorage(null))
    }
}
