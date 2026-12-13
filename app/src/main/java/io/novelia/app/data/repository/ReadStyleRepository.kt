package io.novelia.app.data.repository

import android.provider.OpenableColumns
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import io.novelia.app.constant.AppLog
import io.novelia.app.help.DefaultData
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.help.config.ReadStyleResolver
import io.novelia.app.help.config.parseReadStyleConfig
import io.novelia.app.help.config.parseReadStyleConfigList
import io.novelia.app.utils.FileUtils
import io.novelia.app.utils.GSON
import io.novelia.app.utils.compress.ZipUtils
import io.novelia.app.utils.createFolderReplace
import io.novelia.app.utils.externalCache
import io.novelia.app.utils.externalFiles
import io.novelia.app.utils.getFile
import io.novelia.app.utils.printOnDebug
import splitties.init.appCtx
import java.io.File
import java.io.InputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ReadStyleRepository(
    private val highlightRuleRepository: HighlightRuleRepository,
) {

    val configFilePath: String =
        FileUtils.getPath(appCtx.filesDir, ReadBookConfig.configFileName)
    val shareConfigFilePath: String =
        FileUtils.getPath(appCtx.filesDir, ReadBookConfig.shareConfigFileName)

    fun readConfigs(): List<ReadBookConfig.Config> {
        val configFile = File(configFilePath)
        if (configFile.exists()) {
            try {
                val configs = parseReadStyleConfigList(GSON, configFile.readText()).getOrThrow()
                if (configs.isNotEmpty()) {
                    return configs
                }
            } catch (e: Exception) {
                AppLog.put("读取排版配置文件出错", e)
            }
        }
        return DefaultData.readConfigs
    }

    fun readShareConfig(fallbackConfig: ReadBookConfig.Config): ReadBookConfig.Config {
        val configFile = File(shareConfigFilePath)
        if (configFile.exists()) {
            try {
                return parseReadStyleConfig(GSON, configFile.readText()).getOrThrow()
            } catch (e: Exception) {
                e.printOnDebug()
            }
        }
        return fallbackConfig
    }

    fun save(
        configs: List<ReadBookConfig.Config>,
        shareConfig: ReadBookConfig.Config
    ) {
        // 原子写：两条保存通道（ReadBookConfig.save 与 ReadStyleSaveQueue）会并发落到这里，
        // 「删掉再写」既有杀进程丢配置的窗口，也会让两者互相看到对方写了一半的文件。
        FileUtils.writeTextAtomic(configFilePath, GSON.toJson(configs))
        FileUtils.writeTextAtomic(shareConfigFilePath, GSON.toJson(shareConfig))
    }

    fun getAllPicBgStr(configs: List<ReadBookConfig.Config>): ArrayList<String> {
        val list = arrayListOf<String>()
        configs.forEach {
            if (it.bgType == 2) {
                list.add(it.bgStr)
            }
            if (it.bgTypeNight == 2) {
                list.add(it.bgStrNight)
            }
            if (it.bgTypeEInk == 2) {
                list.add(it.bgStrEInk)
            }
        }
        return list
    }

    fun clearBgAndCache(configs: List<ReadBookConfig.Config>) {
        val bgs = hashSetOf<String>()
        configs.forEach { config ->
            repeat(3) {
                config.getBgPath(it)?.let { path ->
                    bgs.add(path)
                }
            }
        }
        appCtx.externalFiles.getFile("bg").listFiles()?.forEach {
            if (!bgs.contains(it.absolutePath)) {
                it.delete()
            }
        }
        FileUtils.delete(appCtx.externalCache.getFile("readConfig"))
        FileUtils.delete(FileUtils.getPath(appCtx.externalCache, "readConfig.zip"))
    }

    fun saveBackgroundImage(inputStream: InputStream, displayName: String?): String {
        val bgDir = appCtx.externalFiles.getFile("bg")
        bgDir.mkdirs()
        val safeName = displayName
            ?.let { File(it).name }
            ?.takeIf { it.isNotBlank() }
            ?: "read_bg.jpg"
        val baseName = File(safeName).nameWithoutExtension.ifBlank { "read_bg" }
        val extension = File(safeName).extension.ifBlank { "jpg" }
        val bgFile = File(bgDir, "${baseName}_${System.currentTimeMillis()}.$extension")
        if (!FileUtils.writeInputStream(bgFile, inputStream)) {
            error("save read background image failed")
        }
        return bgFile.absolutePath
    }

    @Synchronized
    fun export(config: ReadBookConfig.Config): ByteArray {
        val exportDir = appCtx.externalCache.getFile("readConfigExport")
        exportDir.createFolderReplace()
        val exportConfig = config.copy(
            highlightRules = ArrayList(config.highlightRules.map { it.copy() })
        )
        val exportFiles = arrayListOf<File>()

        addBackgroundFile(exportDir, exportConfig, 0, exportFiles)
        addBackgroundFile(exportDir, exportConfig, 1, exportFiles)
        addBackgroundFile(exportDir, exportConfig, 2, exportFiles)
        exportConfig.textFont = addAssetFile(exportDir, exportConfig.textFont, exportFiles)
        exportConfig.titleFont = addAssetFile(exportDir, exportConfig.titleFont, exportFiles)

        val configFile = exportDir.getFile(ReadBookConfig.configFileName)
        configFile.writeText(GSON.toJson(exportConfig))
        exportFiles.add(configFile)

        val zipFile = appCtx.externalCache.getFile("readConfig.zip")
        FileUtils.delete(zipFile)
        ZipUtils.zipFiles(exportFiles, zipFile)
        return zipFile.readBytes()
    }

    @Synchronized
    fun exportStyles(configs: List<ReadBookConfig.Config>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { output ->
            val names = hashSetOf<String>()
            configs.forEach { config ->
                val base = config.name.trim().replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
                    .trim('.').ifBlank { "style" }
                var name = "$base.zip"
                var sequence = 2
                while (!names.add(name)) name = "$base-${sequence++}.zip"
                output.putNextEntry(ZipEntry(name))
                output.write(export(config))
                output.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    @Synchronized
    fun importStylesIfBundle(
        bytes: ByteArray,
        prepareConfig: (ReadBookConfig.Config) -> ReadBookConfig.Config = { it },
    ): List<ReadBookConfig.Config>? {
        val packages = arrayListOf<ByteArray>()
        var single = false
        ZipInputStream(bytes.inputStream()).use { input ->
            generateSequence { input.nextEntry }.forEach { entry ->
                if (!entry.isDirectory) {
                    if (entry.name == ReadBookConfig.configFileName) single = true
                    else if (entry.name.endsWith(".zip", true)) packages.add(input.readBytes())
                    else single = true
                }
            }
        }
        if (single || packages.isEmpty()) return null
        return packages.map { import(it, prepareConfig) }
    }

    @Synchronized
    fun import(
        byteArray: ByteArray,
        prepareConfig: (ReadBookConfig.Config) -> ReadBookConfig.Config = { it },
    ): ReadBookConfig.Config {
        val configZipPath = FileUtils.getPath(appCtx.externalCache, "readConfig.zip")
        FileUtils.delete(configZipPath)
        val zipFile = FileUtils.createFileIfNotExist(configZipPath)
        zipFile.writeBytes(byteArray)
        val configDir = appCtx.externalCache.getFile("readConfig")
        configDir.createFolderReplace()
        ZipUtils.unZipToPath(zipFile, configDir)
        val configFile = configDir.getFile(ReadBookConfig.configFileName)
        val config: ReadBookConfig.Config =
            prepareConfig(parseReadStyleConfig(GSON, configFile.readText()).getOrThrow())

        config.textFont = importFont(configDir, config.textFont)
        config.titleFont = importFont(configDir, config.titleFont)

        if (config.bgType == 2) {
            val bgName = FileUtils.getName(config.bgStr)
            config.bgStr = bgName
            val bgPath = FileUtils.getPath(appCtx.externalFiles, "bg", bgName)
            if (!FileUtils.exist(bgPath)) {
                val bgFile = configDir.getFile(bgName)
                if (bgFile.exists()) {
                    bgFile.copyTo(File(bgPath))
                }
            }
            config.bgStr = bgPath
        } else if (config.bgType == 0) {
            config.bgStr.toColorInt()
        }
        if (config.bgTypeNight == 2) {
            val bgName = FileUtils.getName(config.bgStrNight)
            config.bgStrNight = bgName
            val bgPath = FileUtils.getPath(appCtx.externalFiles, "bg", bgName)
            if (!FileUtils.exist(bgPath)) {
                val bgFile = configDir.getFile(bgName)
                if (bgFile.exists()) {
                    bgFile.copyTo(File(bgPath))
                }
            }
            config.bgStrNight = bgPath
        } else if (config.bgTypeNight == 0) {
            config.bgStrNight.toColorInt()
        }
        if (config.bgTypeEInk == 2) {
            val bgName = FileUtils.getName(config.bgStrEInk)
            config.bgStrEInk = bgName
            val bgPath = FileUtils.getPath(appCtx.externalFiles, "bg", bgName)
            if (!FileUtils.exist(bgPath)) {
                val bgFile = configDir.getFile(bgName)
                if (bgFile.exists()) {
                    bgFile.copyTo(File(bgPath))
                }
            }
            config.bgStrEInk = bgPath
        } else if (config.bgTypeEInk == 0) {
            config.bgStrEInk.toColorInt()
        }
        config.curTextColor()
        config.curTextAccentColor()
        config.curTextShadowColor()
        if (config.highlightRules.isNotEmpty()) {
            val targetConfigName = config.name.ifBlank { null }
            val highlightRules = config.highlightRules.map { rule ->
                if (targetConfigName.isNullOrBlank()) {
                    rule.copy(configName = null)
                } else {
                    rule.copyWithNewId().copy(configName = listOf(targetConfigName).toJsonArray())
                }
            }
            config.highlightRules = ArrayList(highlightRules)
            highlightRuleRepository.saveForConfig(highlightRules, targetConfigName)
        }
        config.migrateSecondaryStyleIfNeeded()
        return config
    }

    private fun addBackgroundFile(
        exportDir: File,
        config: ReadBookConfig.Config,
        bgIndex: Int,
        exportFiles: MutableList<File>
    ) {
        val sourcePath = ReadStyleResolver.backgroundPath(config, bgIndex) ?: return
        val exportedName = addAssetFile(exportDir, sourcePath, exportFiles)
        if (exportedName.isBlank()) {
            return
        }
        when (bgIndex) {
            0 -> config.bgStr = exportedName
            1 -> config.bgStrNight = exportedName
            2 -> config.bgStrEInk = exportedName
        }
    }

    private fun addAssetFile(
        exportDir: File,
        sourcePath: String,
        exportFiles: MutableList<File>
    ): String {
        if (sourcePath.isBlank()) {
            return ""
        }
        return try {
            val uri = sourcePath.toUri()
            val contentUri = uri.scheme.equals("content", ignoreCase = true)
            val displayName = if (contentUri) {
                runCatching {
                    appCtx.contentResolver.query(
                        uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null,
                    )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                }.getOrNull() ?: "read_asset"
            } else File(sourcePath).name
            val safeName = displayName.trim()
                .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
                .trim('.')
                .ifBlank { "read_asset" }
            // Asset names must not replace the configuration or another exported resource.
            var target = File(exportDir, safeName)
            var sequence = 1
            while (target.exists() || target.name == ReadBookConfig.configFileName) {
                target = File(exportDir, "${sequence++}_$safeName")
            }
            if (contentUri) {
                val input = appCtx.contentResolver.openInputStream(uri) ?: return ""
                input.use { source -> target.outputStream().use { source.copyTo(it) } }
            } else {
                val source = resolveAssetFile(sourcePath) ?: return ""
                source.copyTo(target)
            }
            exportFiles.add(target)
            target.name
        } catch (error: Exception) {
            AppLog.put("导出阅读资源失败: $sourcePath", error)
            ""
        }
    }

    private fun resolveAssetFile(path: String): File? {
        val direct = File(path)
        if (direct.isAbsolute) return direct.takeIf { it.isFile }
        val roots = listOfNotNull(
            appCtx.filesDir,
            appCtx.filesDir.parentFile,
            appCtx.externalFiles,
            appCtx.externalFiles.parentFile,
        )
        val candidates = roots.mapNotNull { root ->
            val base = root.canonicalFile
            File(base, path).canonicalFile.takeIf { it.toPath().startsWith(base.toPath()) }
        } + listOf(
            File(appCtx.externalFiles, "bg/${direct.name}"),
            File(appCtx.filesDir, "bg/${direct.name}"),
        )
        return candidates.firstOrNull { it.isFile }
    }

    private fun importFont(configDir: File, fontName: String): String {
        if (fontName.isEmpty()) {
            return ""
        }
        val fontPath = FileUtils.getPath(appCtx.externalFiles, "font", fontName)
        val fontFile = configDir.getFile(fontName)
        return if (fontFile.exists()) {
            if (!FileUtils.exist(fontPath)) {
                fontFile.copyTo(File(fontPath))
            }
            fontPath
        } else {
            ""
        }
    }
}

