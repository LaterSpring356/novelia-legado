package io.novelia.app.data.repository

import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.ui.config.prefDelegate
import java.io.InputStream

/**
 * Repository boundary for the legacy read style config file.
 *
 * The underlying model is still [ReadBookConfig.Config] because each read style
 * keeps a full layout/background/text configuration. This wrapper centralizes
 * file mutations so UI and ViewModel code do not call persistence helpers directly.
 */
class ReadBookStyleConfigRepository(
    private val readStyleRepository: ReadStyleRepository,
    private val highlightRuleRepository: HighlightRuleRepository,
) {

    fun save() {
        ReadBookConfig.save()
    }

    fun addStyle(): Int {
        val defaults = ReadBookConfig.Config()
        val config = ReadBookConfig.getExportConfig().copy(
            id = defaults.id, name = uniqueName(""),
            bgType = defaults.bgType, bgStr = defaults.bgStr,
            bgTypeNight = defaults.bgTypeNight, bgStrNight = defaults.bgStrNight,
            bgTypeEInk = defaults.bgTypeEInk, bgStrEInk = defaults.bgStrEInk,
            bgAlpha = defaults.bgAlpha,
            darkStatusIcon = defaults.getDarkStatusIcon(),
            darkStatusIconNight = defaults.getDarkStatusIconNight(),
            darkStatusIconEInk = defaults.getDarkStatusIconEInk(),
        )
        ReadBookConfig.configList.add(config)
        save()
        return ReadBookConfig.configList.lastIndex
    }

    fun deleteCurrentStyle(): Boolean {
        val deletedConfigName = ReadBookConfig.durConfig.name
        val deleted = ReadBookConfig.deleteDur()
        if (deleted) {
            highlightRuleRepository.removeConfigBinding(deletedConfigName)
            save()
        }
        return deleted
    }

    fun importCurrentStyle(bytes: ByteArray) {
        val current = ReadBookConfig.durConfig
        ReadBookConfig.durConfig = readStyleRepository.import(bytes) {
            val name = uniqueName(it.name, current.id)
            highlightRuleRepository.renameConfigBinding(current.name, name)
            it.copy(name = name)
        }
        save()
    }

    private var storedGridColumns by prefDelegate("readThemeGridColumns", 4)
    var themeGridColumns: Int
        get() = storedGridColumns.coerceIn(2, 6)
        set(value) { storedGridColumns = value.coerceIn(2, 6) }

    fun renameCurrentStyle(name: String) {
        val current = ReadBookConfig.durConfig
        val replacement = uniqueName(name, current.id)
        highlightRuleRepository.renameConfigBinding(current.name, replacement)
        current.name = replacement
    }

    private fun uniqueName(name: String, exceptId: String? = null): String {
        val used = ReadBookConfig.configList.filter { it.id != exceptId }.map { it.name }.toSet()
        return uniqueName(name, used.toMutableSet())
    }

    private fun uniqueName(name: String, used: MutableSet<String>): String {
        val base = name.ifBlank { "Style" }
        var candidate = base
        var sequence = 2
        while (!used.add(candidate)) candidate = "$base (${sequence++})"
        return candidate
    }

    private fun mutateKeepingSelection(mutation: (ArrayList<ReadBookConfig.Config>) -> Unit) {
        synchronized(ReadBookConfig) {
            val configs = ReadBookConfig.configList
            val readId = configs.getOrNull(ReadBookConfig.readStyleSelect)?.id
            val comicId = configs.getOrNull(ReadBookConfig.comicStyleSelect)?.id
            mutation(configs)
            ReadBookConfig.readStyleSelect = configs.indexOfFirst { it.id == readId }.coerceAtLeast(0)
            ReadBookConfig.comicStyleSelect = configs.indexOfFirst { it.id == comicId }.coerceAtLeast(0)
            save()
        }
    }

    fun moveStyle(fromId: String, toId: String) {
        mutateKeepingSelection { configs ->
            val from = configs.indexOfFirst { it.id == fromId }
            val to = configs.indexOfFirst { it.id == toId }
            if (from >= 5 && to >= 5) configs.add(to, configs.removeAt(from))
        }
    }

    fun moveStylesToEdge(ids: Set<String>, toTop: Boolean) {
        mutateKeepingSelection { configs ->
            val selected = configs.drop(5).filter { it.id in ids }
            configs.removeAll(selected.toSet())
            configs.addAll(if (toTop) 5 else configs.size, selected)
        }
    }

    fun deleteStyles(ids: Set<String>) {
        val names = arrayListOf<String>()
        mutateKeepingSelection { configs ->
            val selected = configs.drop(5).filter { it.id in ids }
            names.addAll(selected.map { it.name })
            configs.removeAll(selected.toSet())
        }
        names.filter { name -> ReadBookConfig.configList.none { it.name == name } }
            .forEach(highlightRuleRepository::removeConfigBinding)
    }

    fun importStyles(bytes: ByteArray, asNew: Boolean) {
        val used = ReadBookConfig.configList.map { it.name }.toMutableSet()
        val prepare: (ReadBookConfig.Config) -> ReadBookConfig.Config = { config ->
            if (asNew) config.copy(name = uniqueName(config.name, used)) else config
        }
        val imported = readStyleRepository.importStylesIfBundle(bytes, prepare)
            ?: listOf(readStyleRepository.import(bytes, prepare))
        mutateKeepingSelection { configs ->
            imported.forEach { config ->
                val existing = if (asNew) -1 else configs.indexOfFirst { it.name == config.name }
                if (existing < 0) configs.add(config)
                else configs[existing] = config.copy(id = configs[existing].id)
            }
        }
    }

    fun exportStyles(ids: Set<String>): ByteArray {
        val configs = ReadBookConfig.configList.filter { it.id in ids }.map { config ->
            val exportConfig = ReadBookConfig.getExportConfig(config)
            exportConfig.copy(highlightRules = ArrayList(highlightRuleRepository.load(config.name)))
        }
        require(configs.isNotEmpty())
        return readStyleRepository.exportStyles(configs)
    }

    fun exportCurrentStyle(): ByteArray {
        val config = ReadBookConfig.getExportConfig().copy(
            highlightRules = ArrayList(highlightRuleRepository.load(ReadBookConfig.durConfig.name))
        )
        return readStyleRepository.export(config)
    }

    fun saveBackgroundImage(inputStream: InputStream, displayName: String?): String {
        return ReadBookConfig.saveBackgroundImage(inputStream, displayName)
    }

    fun setCurrentBackgroundImage(path: String) {
        ReadBookConfig.durConfig.setCurBg(2, path)
        save()
    }

    fun setCurrentBackgroundImageForMode(path: String, isNight: Boolean) {
        if (isNight) {
            ReadBookConfig.durConfig.bgTypeNight = 2
            ReadBookConfig.durConfig.bgStrNight = path
        } else {
            ReadBookConfig.durConfig.bgType = 2
            ReadBookConfig.durConfig.bgStr = path
        }
        save()
    }

}

