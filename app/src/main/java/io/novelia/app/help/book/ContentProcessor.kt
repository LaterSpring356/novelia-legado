package io.novelia.app.help.book

import io.novelia.app.R
import android.os.Build
import io.novelia.app.constant.AppLog
import io.novelia.app.constant.AppPattern
import io.novelia.app.constant.AppPattern.spaceRegex
import io.novelia.app.data.appDb
import io.novelia.app.data.entities.Book
import io.novelia.app.data.entities.BookChapter
import io.novelia.app.data.entities.ReplaceRule
import io.novelia.app.data.novelia.NOVELIA_SECONDARY_MARK
import io.novelia.app.data.novelia.NoveliaBilingualText
import io.novelia.app.data.novelia.NoveliaBookMirror
import io.novelia.app.exception.RegexTimeoutException
import io.novelia.app.help.config.AppConfig
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.utils.ChineseUtils
import io.novelia.app.utils.ImageLinkFormatter
import io.novelia.app.utils.escapeRegex
import io.novelia.app.utils.replace
import io.novelia.app.utils.stackTraceStr
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.CancellationException
import splitties.init.appCtx
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArrayList
import java.util.regex.Pattern

class ContentProcessor private constructor(
    private val bookName: String,
    private val bookOrigin: String
) {

    companion object {
        private val processors = hashMapOf<String, WeakReference<ContentProcessor>>()
        private val isAndroid8 = Build.VERSION.SDK_INT in 26..27

        fun get(book: Book) = get(book.name, book.origin)

        fun get(bookName: String, bookOrigin: String): ContentProcessor {
            val processorWr = processors[bookName + bookOrigin]
            var processor: ContentProcessor? = processorWr?.get()
            if (processor == null) {
                processor = ContentProcessor(bookName, bookOrigin)
                processors[bookName + bookOrigin] = WeakReference(processor)
            }
            return processor
        }

        fun upReplaceRules() {
            processors.forEach {
                it.value.get()?.upReplaceRules()
            }
        }

    }

    private val titleReplaceRules = CopyOnWriteArrayList<ReplaceRule>()
    private val contentReplaceRules = CopyOnWriteArrayList<ReplaceRule>()
    val removeSameTitleCache = hashSetOf<String>()

    init {
        upReplaceRules()
        upRemoveSameTitle()
    }

    fun upReplaceRules() {
        titleReplaceRules.run {
            clear()
            addAll(appDb.replaceRuleDao.findEnabledByTitleScope(bookName, bookOrigin))
        }
        contentReplaceRules.run {
            clear()
            addAll(appDb.replaceRuleDao.findEnabledByContentScope(bookName, bookOrigin))
        }
    }

    private fun upRemoveSameTitle() {
        val book = appDb.bookDao.getBookByOrigin(bookName, bookOrigin) ?: return
        removeSameTitleCache.clear()
        val files = BookHelp.getChapterFiles(book).filter {
            it.endsWith("nr")
        }
        removeSameTitleCache.addAll(files)
    }

    fun getTitleReplaceRules(): List<ReplaceRule> {
        return titleReplaceRules
    }

    /** 内容替换规则的轻量签名：排版缓存正文指纹的组成部分（规则内容编辑即变化）。 */
    fun contentRulesSignature(): Int =
        getContentReplaceRules().toTypedArray().contentHashCode()

    @Suppress("MemberVisibilityCanBePrivate")
    fun getContentReplaceRules(): List<ReplaceRule> {
        return contentReplaceRules
    }

    fun getContent(
        book: Book,
        chapter: BookChapter,
        content: String,
        includeTitle: Boolean = true,
        useReplace: Boolean = true,
        chineseConvert: Boolean = true,
        reSegment: Boolean = true
    ): BookContent {
        var mContent = content
        var sameTitleRemoved = false
        var effectiveReplaceRules: ArrayList<ReplaceRule>? = null
        if (content != "null") {
            //去除重复标题
            val fileName = chapter.getFileName("nr")
            if (!removeSameTitleCache.contains(fileName)) try {
                val name = Pattern.quote(book.name)
                var title = chapter.title.escapeRegex().replace(spaceRegex, "\\\\s*")
                var matcher = Pattern.compile("^(\\s|\\p{P}|${name})*${title}(\\s)*")
                    .matcher(mContent)
                if (matcher.find()) {
                    mContent = mContent.substring(matcher.end())
                    sameTitleRemoved = true
                } else if (useReplace && book.getUseReplaceRule()) {
                    title = Pattern.quote(
                        chapter.getDisplayTitle(
                            contentReplaceRules,
                            chineseConvert = false
                        )
                    )
                    matcher = Pattern.compile("^(\\s|\\p{P}|${name})*${title}(\\s)*")
                        .matcher(mContent)
                    if (matcher.find()) {
                        mContent = mContent.substring(matcher.end())
                        sameTitleRemoved = true
                    }
                }
            } catch (e: Exception) {
                AppLog.put("去除重复标题出错\n${e.localizedMessage}", e)
            }
            if (reSegment &&
                book.getReSegment() &&
                !NoveliaBookMirror.isNoveliaOrigin(book.origin)
            ) {
                //重新分段（Novelia 书源分段已规范，禁用）
                mContent = ContentHelp.reSegment(mContent, chapter.title)
            }
            if (chineseConvert) {
                //简繁转换
                try {
                    when (AppConfig.chineseConverterType) {
                        1 -> mContent = ChineseUtils.t2s(mContent)
                        2 -> mContent = ChineseUtils.s2t(mContent)
                    }
                } catch (_: Exception) {
            appCtx.toastOnUi(R.string.ui_msg_conversion_failed)
                }
            }
            val useHtmlMap = mutableMapOf<String, String>()
            if (AppConfig.adaptSpecialStyle) { //html处理
                mContent = AppPattern.useHtmlRegex.replace(mContent) { matchResult ->
                    val placeholder = "特殊格式的占位不应该被看见${useHtmlMap.size}。"
                    useHtmlMap[placeholder] = "\n${matchResult.value.replace("\n", "")}\n"
                    placeholder
                }
            }
            if (useReplace && book.getUseReplaceRule()) {
                val replaceBook = book.toSearchBook()
                // 替换前保护图片与分页标记，避免数字/人名规则破坏非正文 token。
                val protected = SpecialContentProtector.protect(mContent)
                mContent = protected.content
                //替换
                effectiveReplaceRules = arrayListOf()
                mContent = mContent.lines().joinToString("\n") { it.trim() }
                getContentReplaceRules().forEach { item ->
                    if (item.pattern.isEmpty()) {
                        return@forEach
                    }
                    try {
                        val tmp = if (item.isRegex) {
                            mContent.replace(
                                item.regex,
                                item.replacement,
                                item.getValidTimeoutMillisecond(),
                                chapter,
                                replaceBook
                            )
                        } else {
                            mContent.replace(item.pattern, item.replacement)
                        }
                        if (mContent != tmp) {
                            effectiveReplaceRules.add(item)
                            mContent = tmp
                        }
                    } catch (e: RegexTimeoutException) {
                        item.isEnabled = false
                        appDb.replaceRuleDao.update(item)
                        mContent = item.name + e.stackTraceStr
                    } catch (_: CancellationException) {
                    } catch (e: Exception) {
                        AppLog.put("替换净化: 规则 ${item.name}替换出错.\n${mContent}", e)
            appCtx.toastOnUi(appCtx.getString(R.string.ui_msg_replace_rule_failed, item.name))
                    }
                }
                mContent = protected.restore(mContent)
            }
            useHtmlMap.forEach { (placeholder, originalContent) ->
                mContent = mContent.replace(placeholder, originalContent)
            }
            if (AppConfig.showImageLink) {
                mContent = ImageLinkFormatter.format(mContent, chapter.url)
            }
        }
        if (includeTitle) {
            //重新添加标题
            mContent = chapter.getDisplayTitle(
                getTitleReplaceRules(),
                useReplace = useReplace && book.getUseReplaceRule()
            ) + "\n" + mContent
        }
        if (isAndroid8) {
            mContent = mContent.replace('\u00A0', ' ')
        }
        val contents = arrayListOf<String>()
        // 辅字段下标：供新渲染管线应用弱化样式（辅字号/辅字色）
        val secondaryIndexes = sortedSetOf<Int>()
        mContent.split("\n").forEach { str ->
            val paragraph = str.trim {
                it.code <= 0x20 || it == '　'
            }
            if (paragraph.isNotEmpty()) {
                if (contents.isEmpty() && includeTitle) {
                    contents.add(paragraph)
                } else if (paragraph.startsWith(NOVELIA_SECONDARY_MARK)) {
                    // 辅字段不在文首塞「　」：排版时用主字 indent 像素对齐，避免字号差导致缩进错位。
                    // C4 转正后新渲染管线不消费标记字符（旧 View 排版链已退役），残留的 U+E000
                    // 会以字体回退字形显示在每条辅行行首——在此剥掉，渲染/搜索/朗读坐标空间随之统一
                    // 剥掉标记字符（C4 管线不消费 U+E000，残留会显示为字体回退字形），
                    // 同时记录辅行下标供新管线应用弱化样式；辅行不加缩进（镜像缩进由排版处理）
                    val normalized = NoveliaBilingualText.normalizeSecondaryParagraph(paragraph)
                        .replace(NOVELIA_SECONDARY_MARK, "")
                    if (normalized.isNotEmpty()) {
                        contents.add(normalized)
                        secondaryIndexes.add(contents.lastIndex)
                    }
                } else {
                    contents.add("${ReadBookConfig.paragraphIndent}$paragraph")
                }
            }
        }
        return BookContent(sameTitleRemoved, contents, effectiveReplaceRules, secondaryIndexes)
    }

}

