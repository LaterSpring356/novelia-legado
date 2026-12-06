// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.constant

object NoveliaCompliance {
    private val ReleaseTag = Regex("""^\d+\.\d+\.\d+(?:-beta\.\d+)?$""")

    fun sourceCodeUrl(repositoryUrl: String, versionName: String): String {
        val repository = repositoryUrl.trim().trimEnd('/')
        if (repository.isEmpty()) return ""
        return if (ReleaseTag.matches(versionName)) {
            "$repository/tree/$versionName"
        } else {
            repository
        }
    }
}
