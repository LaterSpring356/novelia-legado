import java.security.MessageDigest

buildscript {
    extra.apply {
        set("compile_sdk_version", 36)
        set("build_tool_version", "34.0.0")
    }
}

plugins {
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.parcelize) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.download) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.baselineprofile) apply false
}

tasks.register("verifyOxygenXSnapshot") {
    group = "verification"
    description = "Verifies the checksum-pinned OxygenX snapshot and prepared Maven repository."
    doLast {
        val manifestFile = layout.projectDirectory.file("vendor/oxygenx/manifest.json").asFile
        val manifest = manifestFile.readText(Charsets.UTF_8)
        fun manifestValue(key: String): String =
            Regex("\"${Regex.escape(key)}\"\\s*:\\s*\"([^\"]+)\"")
                .find(manifest)
                ?.groupValues
                ?.get(1)
                ?: throw GradleException("OxygenX manifest is missing '$key'")

        val archive = layout.projectDirectory.file("vendor/oxygenx/${manifestValue("archive")}").asFile
        val expectedSha256 = manifestValue("sha256")
        val actualSha256 = MessageDigest.getInstance("SHA-256")
            .digest(archive.readBytes())
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        check(actualSha256 == expectedSha256) {
            "OxygenX archive checksum mismatch: expected $expectedSha256, got $actualSha256"
        }

        val marker = layout.projectDirectory.file(".gradle/oxygenx/$actualSha256/maven/.complete").asFile
        check(marker.isFile) { "OxygenX repository is not prepared; run a Gradle build first" }
        check(marker.readText(Charsets.UTF_8).trim() == actualSha256) {
            "OxygenX repository marker does not match the pinned archive"
        }
    }
}

tasks.register<Delete>("clean") {
    delete(rootProject.layout.buildDirectory)
}
