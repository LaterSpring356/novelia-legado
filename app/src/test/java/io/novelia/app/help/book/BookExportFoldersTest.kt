package io.novelia.app.help.book

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class BookExportFoldersTest {
    @Test
    fun preservesAuthorThenTitle() {
        assertArrayEquals(arrayOf("作者", "作品 第一卷"), bookExportFolderNames(" 作者 ", "作品 第一卷"))
    }

    @Test
    fun metadataCannotIntroduceExtraDirectoriesOrTraversal() {
        assertArrayEquals(arrayOf(".._作者", "_._卷__"), bookExportFolderNames("../作者", "\\./卷:*"))
        assertArrayEquals(arrayOf("_", "_"), bookExportFolderNames("..", " "))
    }
}
