package io.novelia.app.ui.about

import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThirdPartyLicensesModelsTest {

    @Test
    fun summaryCombinesVersionAndLicenseNames() {
        val library = LicenseLibraryUi(
            id = "test-library",
            name = "Test Library",
            version = "1.2.3",
            licenses = persistentListOf(
                LicenseUi(name = "MIT License"),
                LicenseUi(name = "Apache License 2.0"),
            ),
        )

        assertEquals("1.2.3 · MIT License · Apache License 2.0", library.summary)
    }

    @Test
    fun summaryOmitsBlankValues() {
        val library = LicenseLibraryUi(
            id = "test-library",
            name = "Test Library",
            version = " ",
            licenses = persistentListOf(LicenseUi(name = "")),
        )

        assertNull(library.summary)
    }

    @Test
    fun httpUrlOrNullOnlyAllowsWebLinks() {
        assertEquals("https://example.com/license", httpUrlOrNull(" https://example.com/license "))
        assertEquals("HTTP://example.com", httpUrlOrNull("HTTP://example.com"))
        assertNull(httpUrlOrNull("file:///tmp/LICENSE"))
        assertNull(httpUrlOrNull(null))
    }
}
