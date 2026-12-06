package io.novelia.app.ui.main.bookshelf

import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaFavoredFolder
import io.novelia.app.domain.novelia.NoveliaShelfIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoredFolderPickerSheetTest {

    @Test
    fun `empty folders resolve to null`() {
        assertNull(resolveDefaultFavoredId(emptyList(), "any"))
    }

    @Test
    fun `current favored id wins when present`() {
        val folders = listOf(
            folder("default", "默认"),
            folder("a", "追更"),
        )
        assertEquals("a", resolveDefaultFavoredId(folders, "a"))
    }

    @Test
    fun `missing current falls back to default then first`() {
        val withDefault = listOf(
            folder("a", "追更"),
            folder(NoveliaShelfIds.DEFAULT_FOLDER, "默认"),
        )
        assertEquals(
            NoveliaShelfIds.DEFAULT_FOLDER,
            resolveDefaultFavoredId(withDefault, "gone"),
        )
        val withoutDefault = listOf(folder("a", "追更"), folder("b", "完结"))
        assertEquals("a", resolveDefaultFavoredId(withoutDefault, null))
    }

    private fun folder(id: String, title: String) =
        NoveliaFavoredFolder(id, title, NoveliaContentKind.Web)
}