package io.novelia.app.ui.widget.components.importComponents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ImportStateTest {

    @Test
    fun duplicateItemsReceiveStableUniqueEntryIds() {
        val first = ImportItemWrapper(data = "same")
        val second = ImportItemWrapper(data = "same")

        assertNotEquals(first.entryId, second.entryId)
        assertEquals(first.entryId, first.copy(isSelected = false).entryId)
        assertEquals(second.entryId, second.copy(status = ImportStatus.Update).entryId)
    }
}
