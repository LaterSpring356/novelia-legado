package io.novelia.app.data.novelia.forum

/**
 * Hard gate for Novelia forum write APIs (create/update/delete article & comment).
 * Default on so replies and posts go to the real API.
 */
object NoveliaForumWriteGuard {
    @Volatile
    var enabled: Boolean = true

    fun ensureWritable() {
        if (!enabled) {
            throw NoveliaForumWriteDisabledException()
        }
    }
}

class NoveliaForumWriteDisabledException :
    IllegalStateException("论坛写入已关闭（开发保护，未对真实 API 写入）")

