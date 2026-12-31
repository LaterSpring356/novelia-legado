// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.domain.model

/** 恢复类别的整体策略。 */
enum class RestoreMode {
    /** 按稳定身份合并备份，保留应用独有记录。 */
    USE_BACKUP,
    /** 应用已有记录优先，只补充应用缺少的备份记录。 */
    KEEP_APPLICATION,
    /** 按类别选择恢复方式。 */
    BY_CATEGORY,
    /** 清空所选类别后完整导入备份；当前本地链路对可安全清空的类别生效。 */
    CLEAR_THEN_RESTORE,
}
