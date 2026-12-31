// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import io.novelia.app.domain.model.BackupConfigKeyStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupConfigIntegrityCheckerTest {

    @Test
    fun `classifies failed unsupported ignored and written keys with priority`() {
        val report = BackupConfigIntegrityChecker.check(
            snapshotKeys = setOf("a", "b", "c", "d", "e"),
            written = setOf("b", "d", "e"),
            ignored = setOf("c", "d"),
            unsupported = setOf("b", "c"),
            failed = setOf("a", "b"),
        )

        assertEquals(BackupConfigKeyStatus.WRITE_FAILED, report.statuses["a"])
        assertEquals(BackupConfigKeyStatus.WRITE_FAILED, report.statuses["b"])
        assertEquals(BackupConfigKeyStatus.UNSUPPORTED, report.statuses["c"])
        assertEquals(BackupConfigKeyStatus.IGNORED, report.statuses["d"])
        assertEquals(BackupConfigKeyStatus.WRITTEN, report.statuses["e"])
    }

    @Test
    fun `required missing keys are reported as default or not set`() {
        val report = BackupConfigIntegrityChecker.check(
            snapshotKeys = setOf("a"),
            written = setOf("a"),
            ignored = emptySet(),
            unsupported = emptySet(),
            requiredKeys = setOf("a", "b", "c"),
            defaultKeys = setOf("b"),
        )

        assertEquals(BackupConfigKeyStatus.WRITTEN, report.statuses["a"])
        assertEquals(BackupConfigKeyStatus.DEFAULT, report.statuses["b"])
        assertEquals(BackupConfigKeyStatus.NOT_SET, report.statuses["c"])
    }
}