// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.domain.model

/** Pure checks shared by TXT/EPUB export and re-import tests. */
object ExportIntegrityRules {

    fun isValidTxt(bytes: ByteArray): Boolean = bytes.isNotEmpty()

    fun isValidEpub(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 'P'.code.toByte() &&
            bytes[1] == 'K'.code.toByte() &&
            bytes[2] == 3.toByte() &&
            bytes[3] == 4.toByte()

    fun missingImages(
        imageUrls: Iterable<String>,
        exists: (String) -> Boolean,
    ): Set<String> = imageUrls.filterNot(exists).toSet()
}
