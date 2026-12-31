// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import java.io.File

/**
 * 清空恢复的纯载荷门禁。
 *
 * 只有完整的载荷组全部存在且可解析时才允许清空本机数据。
 * 明确为空是有效备份状态，已选择时应清空为对应空结果；缺失或损坏不得触发删除。
 */
internal object BackupRestorePayloadPolicy {

    fun hasCompleteRestorablePayloadGroup(category: String, root: File): Boolean {
        val files = BackupRestoreCategoryCatalog.payloadFiles(root, category)
            .map { File(root, it) }
        if (files.isEmpty()) return false
        return files.all { file ->
            when {
                file.name in BackupConfigPayloadCodec.allPreferenceFileNames ->
                    runCatching { BackupConfigPayloadCodec.decodeCategory(file.readText()) }.isSuccess
                file.name == "config.xml" ->
                    runCatching { readBackupConfigXml(file) }.isSuccess
                else -> BackupManifestScanner.countPayloadItems(file) != null
            }
        }
    }
}