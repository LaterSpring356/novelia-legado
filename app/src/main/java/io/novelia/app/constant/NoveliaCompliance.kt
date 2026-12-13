// SPDX-License-Identifier: GPL-3.0-only

package io.novelia.app.constant

object NoveliaCompliance {
    private val ReleaseTag = Regex("""^(\d+)\.(\d+)\.(\d+)(?:-(beta)\.(\d+)|-(dev)\.([0-9a-fA-F]+)|_(debug)|-(noR8))?$""")

    enum class ReleaseChannel {
        Stable,
        Beta,
        Dev,
    }

    fun channelOf(versionName: String): ReleaseChannel {
        val parsed = parseVersion(versionName) ?: return ReleaseChannel.Stable
        return parsed.channel
    }

    fun sourceCodeUrl(repositoryUrl: String, versionName: String): String {
        val repository = repositoryUrl.trim().trimEnd('/')
        if (repository.isEmpty()) return ""
        val parsed = parseVersion(versionName)
        return if (parsed != null && !parsed.isLocalBuild) {
            "$repository/tree/${versionName.trim()}"
        } else {
            repository
        }
    }

    fun releasesUrl(repositoryUrl: String): String {
        val repository = repositoryUrl.trim().trimEnd('/')
        return if (repository.isEmpty()) "" else "$repository/releases"
    }

    /**
     * 按当前安装通道过滤候选 Release：
     * - 正式版（X.Y.Z）只接收非 prerelease 的正式版；
     * - Beta 版接收 Beta 与正式版，忽略 dev 快照；
     * - dev / debug / noR8 接收 dev、Beta 与正式版。
     */
    fun acceptsRelease(
        candidateTag: String,
        candidatePrerelease: Boolean,
        currentVersion: String,
    ): Boolean {
        val candidate = parseVersion(candidateTag) ?: return false
        if (candidate.isLocalBuild) return false
        return when (channelOf(currentVersion)) {
            ReleaseChannel.Stable -> !candidatePrerelease && candidate.channel == ReleaseChannel.Stable
            ReleaseChannel.Beta -> candidate.channel == ReleaseChannel.Stable || candidate.channel == ReleaseChannel.Beta
            ReleaseChannel.Dev -> true
        }
    }

    fun isNewerVersion(candidate: String, current: String): Boolean {
        val candidateVersion = parseVersion(candidate) ?: return false
        val currentVersion = parseVersion(current) ?: return false
        if (candidateVersion.isLocalBuild) return false

        if (candidateVersion.major != currentVersion.major) {
            return candidateVersion.major > currentVersion.major
        }
        if (candidateVersion.minor != currentVersion.minor) {
            return candidateVersion.minor > currentVersion.minor
        }
        if (candidateVersion.patch != currentVersion.patch) {
            return candidateVersion.patch > currentVersion.patch
        }

        if (currentVersion.isLocalBuild && candidateVersion.channel == ReleaseChannel.Stable) {
            return false
        }

        if (candidateVersion.rank != currentVersion.rank) {
            return candidateVersion.rank > currentVersion.rank
        }

        return when (candidateVersion.channel) {
            ReleaseChannel.Stable -> false
            ReleaseChannel.Beta -> (candidateVersion.beta ?: 0) > (currentVersion.beta ?: 0)
            ReleaseChannel.Dev -> {
                if (currentVersion.isLocalBuild) {
                    true
                } else {
                    !candidateVersion.devSha.isNullOrEmpty() &&
                        !candidateVersion.devSha.equals(currentVersion.devSha, ignoreCase = true)
                }
            }
        }
    }

    private data class ParsedVersion(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val channel: ReleaseChannel,
        val beta: Int? = null,
        val devSha: String? = null,
        val isLocalBuild: Boolean = false,
    ) {
        /** 同一 X.Y.Z 下优先级：Stable(3) > Beta(2) > Dev(1) > LocalBuild(0) */
        val rank: Int
            get() = when {
                isLocalBuild -> 0
                channel == ReleaseChannel.Dev -> 1
                channel == ReleaseChannel.Beta -> 2
                else -> 3
            }
    }

    private fun parseVersion(value: String): ParsedVersion? {
        val match = ReleaseTag.matchEntire(value.trim()) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: return null
        val minor = match.groupValues[2].toIntOrNull() ?: return null
        val patch = match.groupValues[3].toIntOrNull() ?: return null
        return when {
            match.groupValues[4] == "beta" -> ParsedVersion(
                major = major,
                minor = minor,
                patch = patch,
                channel = ReleaseChannel.Beta,
                beta = match.groupValues[5].toIntOrNull() ?: return null,
            )
            match.groupValues[6] == "dev" -> ParsedVersion(
                major = major,
                minor = minor,
                patch = patch,
                channel = ReleaseChannel.Dev,
                devSha = match.groupValues[7],
            )
            match.groupValues[8] == "debug" || match.groupValues[9] == "noR8" -> ParsedVersion(
                major = major,
                minor = minor,
                patch = patch,
                channel = ReleaseChannel.Dev,
                isLocalBuild = true,
            )
            else -> ParsedVersion(
                major = major,
                minor = minor,
                patch = patch,
                channel = ReleaseChannel.Stable,
            )
        }
    }
}
