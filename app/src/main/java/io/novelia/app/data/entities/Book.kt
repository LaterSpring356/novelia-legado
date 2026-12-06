package io.novelia.app.data.entities

import android.os.Parcelable
import io.novelia.app.help.book.applyTagGroupRulesForBook
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import io.novelia.app.constant.AppPattern
import io.novelia.app.constant.BookType
import io.novelia.app.constant.PageAnim
import io.novelia.app.data.appDb
import io.novelia.app.data.novelia.NoveliaWebEngine
import io.novelia.app.data.novelia.NoveliaWebLanguageMode
import io.novelia.app.data.novelia.NoveliaWebReaderSettings
import io.novelia.app.data.novelia.NoveliaWebReaderSettingsStore
import io.novelia.app.data.novelia.NoveliaWebTranslationMode
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.ContentProcessor
import io.novelia.app.help.book.getFolderNameNoCache
import io.novelia.app.help.book.isEpub
import io.novelia.app.help.book.isImage
import io.novelia.app.help.book.simulatedTotalChapterNum
import io.novelia.app.help.config.AppConfig
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.model.ReadBook
import io.novelia.app.utils.GSON
import io.novelia.app.utils.fromJsonObject
import kotlinx.parcelize.IgnoredOnParcel
import kotlinx.parcelize.Parcelize
import java.nio.charset.Charset
import java.time.LocalDate
import kotlin.math.max

@Parcelize
@TypeConverters(Book.Converters::class)
@Entity(
    tableName = "books",
    indices = [
        Index(value = ["name", "author"], unique = false),
        Index(value = ["durChapterTime"], unique = false),
        Index(value = ["origin"], unique = false)
    ]
)
data class Book(
    // 详情页Url(本地书源存储完整文件路径)
    @PrimaryKey
    @ColumnInfo(defaultValue = "")
    override var bookUrl: String = "",
    // 目录页Url (toc=table of Contents)
    @ColumnInfo(defaultValue = "")
    var tocUrl: String = "",
    // 书源URL(默认BookType.local)
    @ColumnInfo(defaultValue = BookType.localTag)
    var origin: String = BookType.localTag,
    //书源名称 or 本地书籍文件名
    @ColumnInfo(defaultValue = "")
    var originName: String = "",
    // 书籍名称(书源获取)
    @ColumnInfo(defaultValue = "")
    override var name: String = "",
    // 作者名称(书源获取)
    @ColumnInfo(defaultValue = "")
    override var author: String = "",
    // 分类信息(书源获取)
    override var kind: String? = null,
    // 分类信息(用户修改)
    var customTag: String? = null,
    // 封面Url(书源获取)
    var coverUrl: String? = null,
    // 封面Url(用户修改)
    var customCoverUrl: String? = null,
    // 简介内容(书源获取)
    var intro: String? = null,
    // 简介内容(用户修改)
    var customIntro: String? = null,
    var remark: String? = null,
    // 自定义字符集名称(仅适用于本地书籍)
    var charset: String? = null,
    // 类型,详见BookType
    @ColumnInfo(defaultValue = "0")
    var type: Int = BookType.text,
    // 自定义分组索引号
    @ColumnInfo(defaultValue = "0")
    var group: Long = 0,
    // 单独标记为私密书籍（与所属分组无关；私密判定 = 本标记 ∪ 所属私密分组）
    //
    // 关于备份：这个字段会随 bookshelf.json 明文进本地/云备份（Gson 不认 @Transient）。
    // 这是刻意的——书架备份本来就含书名、作者、简介，私密标记只是书架结构的一部分，
    // 单独把它剔出去会导致恢复后"哪些书是私密"丢失、反而把内容暴露在公开书架上。
    // 真正的敏感凭据（密码校验值与生物信封）不进备份：local_ui_status DataStore 整体不在备份链路。
    @ColumnInfo(defaultValue = "0")
    var isPrivate: Boolean = false,
    // 最新章节标题
    var latestChapterTitle: String? = null,
    // 最新章节标题更新时间
    @ColumnInfo(defaultValue = "0")
    var latestChapterTime: Long = System.currentTimeMillis(),
    // 最近一次更新书籍信息的时间
    @ColumnInfo(defaultValue = "0")
    var lastCheckTime: Long = System.currentTimeMillis(),
    // 最近一次发现新章节的数量
    @ColumnInfo(defaultValue = "0")
    var lastCheckCount: Int = 0,
    // 书籍目录总数
    @ColumnInfo(defaultValue = "0")
    var totalChapterNum: Int = 0,
    // 当前章节名称
    var durChapterTitle: String? = null,
    // 当前章节索引
    @ColumnInfo(defaultValue = "0")
    var durChapterIndex: Int = 0,
    // 当前阅读的进度(首行字符的索引位置)
    @ColumnInfo(defaultValue = "0")
    var durChapterPos: Int = 0,
    // 最近一次阅读书籍的时间(打开正文的时间)
    @ColumnInfo(defaultValue = "0")
    var durChapterTime: Long = System.currentTimeMillis(),
    //字数
    override var wordCount: String? = null,
    // 刷新书架时更新书籍信息
    @ColumnInfo(defaultValue = "1")
    var canUpdate: Boolean = true,
    // 仅停止此书后续阅读记录，保留历史与阅读进度。
    @ColumnInfo(defaultValue = "0")
    var disableReadRecord: Boolean = false,
    // 手动排序
    @ColumnInfo(defaultValue = "0")
    var order: Int = 0,
    //书源排序
    @ColumnInfo(defaultValue = "0")
    var originOrder: Int = 0,
    // 自定义书籍变量信息(用于书源规则检索书籍信息)
    override var variable: String? = null,
    //阅读设置
    var readConfig: ReadConfig? = null,
    //同步时间
    @ColumnInfo(defaultValue = "0")
    var syncTime: Long = 0L,
    // 加入书架时间；旧书迁移为 0，排序时退回 order
    @ColumnInfo(defaultValue = "0")
    var addedAt: Long = 0L,
    // 同系列多卷收纳：seriesId 为空表示未收纳；seriesOrder 只在系列内排序。
    var seriesId: String? = null,
    @ColumnInfo(defaultValue = "0")
    var seriesOrder: Int = 0,
) : Parcelable, BaseBook {

    init {
        kind = kind?.take(1000)
        intro = intro?.take(5000)
        customTag = customTag?.take(1000)
        customIntro = customIntro?.take(5000)
        remark = remark?.take(1000)
        latestChapterTitle = latestChapterTitle?.take(200)
        durChapterTitle = durChapterTitle?.take(200)
    }

    @delegate:Transient
    @delegate:Ignore
    @IgnoredOnParcel
    override val variableMap: HashMap<String, String> by lazy {
        GSON.fromJsonObject<HashMap<String, String>>(variable).getOrNull() ?: hashMapOf()
    }

    @Ignore
    @IgnoredOnParcel
    override var infoHtml: String? = null

    @Ignore
    @IgnoredOnParcel
    override var tocHtml: String? = null

    @Ignore
    @IgnoredOnParcel
    var downloadUrls: List<String>? = null

    @Ignore
    @IgnoredOnParcel
    private var folderName: String? = null

    @get:Ignore
    @IgnoredOnParcel
    val lastChapterIndex get() = totalChapterNum - 1

    fun getRealAuthor() = author.replace(AppPattern.authorRegex, "")

    fun getUnreadChapterNum() = max(simulatedTotalChapterNum() - durChapterIndex - 1, 0)

    fun getDisplayCover() = if (customCoverUrl.isNullOrEmpty()) coverUrl else customCoverUrl

    fun getDisplayIntro() = if (customIntro.isNullOrEmpty()) intro else customIntro

    //自定义简介有自动更新的需求时，可通过更新intro再调用upCustomIntro()完成
    @Suppress("unused")
    fun upCustomIntro() {
        customIntro = intro
    }

    fun fileCharset(): Charset {
        return charset(charset ?: "UTF-8")
    }

    @IgnoredOnParcel
    val config: ReadConfig
        get() {
            if (readConfig == null) {
                readConfig = ReadConfig()
            }
            return readConfig!!
        }

    fun setReverseToc(reverseToc: Boolean) {
        config.reverseToc = reverseToc
    }

    fun getReverseToc(): Boolean {
        return config.reverseToc
    }

    // 音频片头（秒）的 setter 和 getter
    fun setOpenCredits(openCredits: Int) {
        config.openCredits = openCredits
    }

    fun getOpenCredits(): Int {
        return config.openCredits
    }

    // 音频片尾（秒）的 setter 和 getter
    fun setCloseCredits(closeCredits: Int) {
        config.closeCredits = closeCredits
    }

    fun getCloseCredits(): Int {
        return config.closeCredits
    }

    // 音频播放模式 的 setter 和 getter
    fun setPlayMode(playMode: Int) {
        config.playMode = playMode
    }

    fun getPlayMode(): Int {
        return config.playMode
    }

    // 音频增益（mB） 的 setter 和 getter
    fun setAudioGain(audioGain: Int) {
        config.audioGain = audioGain
    }

    fun getAudioGain(): Int {
        return config.audioGain
    }

    fun setUseReplaceRule(useReplaceRule: Boolean) {
        config.useReplaceRule = useReplaceRule
    }

    fun getUseReplaceRule(): Boolean {
        val useReplaceRule = config.useReplaceRule
        if (useReplaceRule != null) {
            return useReplaceRule
        }
        //图片类书源 epub本地 默认关闭净化
        if (isImage || isEpub) {
            return false
        }
        return AppConfig.replaceEnableDefault
    }

    fun setReSegment(reSegment: Boolean) {
        config.reSegment = reSegment
    }

    fun getReSegment(): Boolean {
        return config.reSegment
    }

    fun setPageAnim(pageAnim: Int?) {
        config.pageAnim = pageAnim
    }

    fun getPageAnim(): Int {
        var pageAnim = config.pageAnim
            ?: if (type and BookType.image > 0) PageAnim.scrollPageAnim else ReadBookConfig.pageAnim
        if (pageAnim < 0) {
            pageAnim = ReadBookConfig.pageAnim
        }
        return pageAnim
    }

    fun setImageStyle(imageStyle: String?) {
        config.imageStyle = imageStyle
    }

    fun getImageStyle(): String? {
        return config.imageStyle
    }

    fun setTtsEngine(ttsEngine: String?) {
        config.ttsEngine = ttsEngine
    }

    fun getTtsEngine(): String? {
        return config.ttsEngine
    }

    fun setTtsEngineJp(ttsEngine: String?) {
        config.ttsEngineJp = ttsEngine
    }

    fun getTtsEngineJp(): String? {
        return config.ttsEngineJp
    }

    fun setSplitLongChapter(limitLongContent: Boolean) {
        config.splitLongChapter = limitLongContent
    }

    fun getSplitLongChapter(): Boolean {
        return config.splitLongChapter
    }

    // readSimulating 的 setter 和 getter
    fun setReadSimulating(readSimulating: Boolean) {
        config.readSimulating = readSimulating
    }

    fun getReadSimulating(): Boolean {
        return config.readSimulating
    }

    // startDate 的 setter 和 getter
    fun setStartDate(startDate: LocalDate?) {
        config.startDate = startDate?.toString()
    }

    fun getStartDate(): LocalDate? {
        if (!config.readSimulating || config.startDate == null) {
            return LocalDate.now()
        }
        return try {
            LocalDate.parse(config.startDate)
        } catch (e: Exception) {
            println("解析日期失败: ${config.startDate}, 错误: ${e.message}")
            LocalDate.now()
        }
    }

    // startChapter 的 setter 和 getter
    fun setStartChapter(startChapter: Int) {
        config.startChapter = startChapter
    }

    fun getStartChapter(): Int {
        if (config.readSimulating) return config.startChapter ?: 0
        return this.durChapterIndex
    }

    fun setTranslationMode(enabled: Boolean) {
        config.translationMode = enabled
    }

    fun getTranslationMode(): Boolean {
        return config.translationMode
    }

    fun getNoveliaWebReaderSettings(): NoveliaWebReaderSettings {
        NoveliaWebReaderSettingsStore.load(bookUrl)?.let { return it }
        return NoveliaWebReaderSettings(
            language = config.noveliaWebLanguage?.let(NoveliaWebLanguageMode::fromWire)
                ?: NoveliaWebReaderSettingsStore.defaultLanguage(),
            translationMode = NoveliaWebTranslationMode.fromWire(config.noveliaWebTranslationMode),
            engines = NoveliaWebEngine.parseOrder(config.noveliaWebEngines),
            showTranslationSource = config.noveliaWebShowSource,
        )
    }

    fun setNoveliaWebReaderSettings(settings: NoveliaWebReaderSettings) {
        config.noveliaWebLanguage = settings.language.wire
        config.noveliaWebTranslationMode = settings.translationMode.wire
        config.noveliaWebEngines = NoveliaWebEngine.encodeOrder(settings.effectiveEngines)
        config.noveliaWebShowSource = settings.showTranslationSource
        // Mutual exclusion with client LLM translation.
        config.translationMode = false
        NoveliaWebReaderSettingsStore.save(bookUrl, settings)
    }

    // dailyChapters 的 setter 和 getter
    fun setDailyChapters(dailyChapters: Int) {
        config.dailyChapters = dailyChapters
    }

    fun getDailyChapters(): Int {
        return config.dailyChapters
    }

    fun getDelTag(tag: Long): Boolean {
        return config.delTag and tag == tag
    }

    fun addDelTag(tag: Long) {
        config.delTag = config.delTag and tag
    }

    fun removeDelTag(tag: Long) {
        config.delTag = config.delTag and tag.inv()
    }

    fun getFolderName(): String {
        folderName?.let {
            return it
        }
        //防止书名过长,只取9位
        folderName = getFolderNameNoCache()
        return folderName!!
    }

    fun toSearchBook() = SearchBook(
        name = name,
        author = author,
        kind = kind,
        bookUrl = bookUrl,
        origin = origin,
        originName = originName,
        type = type,
        wordCount = wordCount,
        latestChapterTitle = latestChapterTitle,
        coverUrl = coverUrl,
        intro = intro,
        tocUrl = tocUrl,
        originOrder = originOrder,
        variable = variable
    ).apply {
        this.infoHtml = this@Book.infoHtml
        this.tocHtml = this@Book.tocHtml
    }

    /**
     * 迁移旧的书籍的一些信息到新的书籍中
     */
    fun migrateTo(newBook: Book, toc: List<BookChapter>): Book {
        newBook.durChapterIndex = BookHelp
            .getDurChapter(durChapterIndex, durChapterTitle, toc, totalChapterNum)
        newBook.durChapterTitle = toc[newBook.durChapterIndex].getDisplayTitle(
            ContentProcessor.get(newBook.name, newBook.origin).getTitleReplaceRules(),
            getUseReplaceRule()
        )
        newBook.durChapterPos = durChapterPos
        newBook.durChapterTime = durChapterTime
        newBook.group = group
        newBook.order = order
        newBook.addedAt = addedAt
        newBook.customCoverUrl = customCoverUrl
        newBook.customIntro = customIntro
        newBook.customTag = customTag
        newBook.canUpdate = canUpdate
        newBook.disableReadRecord = disableReadRecord
        if (config.fixedType) {
            newBook.type = type
        }
        newBook.readConfig = readConfig
        if (newBook.wordCount.isNullOrBlank()) {
            newBook.wordCount = wordCount
        }
        return newBook
    }

    fun createBookMark(): Bookmark {
        return Bookmark(
            bookName = name,
            bookAuthor = author,
        )
    }

    fun stampAddedAtIfMissing(now: Long = System.currentTimeMillis()) {
        if (addedAt == 0L) addedAt = now
    }

    fun save() {
        applyTagGroupRulesForBook(this)
        if (appDb.bookDao.has(bookUrl)) {
            appDb.bookDao.update(this)
        } else {
            stampAddedAtIfMissing()
            appDb.bookDao.insert(this)
        }
    }

    fun delete() {
        if (ReadBook.book?.bookUrl == bookUrl) {
            ReadBook.book = null
        }
        appDb.bookChapterDao.delByBook(bookUrl)
        appDb.bookDao.delete(this)
    }

    @Suppress("ConstPropertyName")
    companion object {
        const val hTag = 2L
        const val rubyTag = 4L
        const val imgStyleDefault = "DEFAULT"
        const val imgStyleFull = "FULL"
        const val imgStyleText = "TEXT"
        const val imgStyleSingle = "SINGLE"
    }

    @Parcelize
    data class ReadConfig(
        var reverseToc: Boolean = false,
        var pageAnim: Int? = null,
        var reSegment: Boolean = false,
        var imageStyle: String? = null,
        var useReplaceRule: Boolean? = null,// 正文使用净化替换规则
        var delTag: Long = 0L,//去除标签
        var ttsEngine: String? = null,
        var ttsEngineJp: String? = null,// 日文语言槽引擎（朗读语言=日文时优先使用）
        var splitLongChapter: Boolean = true,
        var readSimulating: Boolean = false,
        var startDate: String? = null,
        var startChapter: Int? = null,     // 用户设置的起始章节
        var dailyChapters: Int = 3,    // 用户设置的每日更新章节数

        val mangaColorFilter: String? = null,
        var mangaScrollMode: Int? = null,
        var webtoonSidePaddingDp: Int? = null,
        var mangaBackground: String? = null,

        var fixedType: Boolean = false, // 固定书籍类型,不随书源更新

        var translationMode: Boolean = false, // 是否启用翻译阅读模式

        /** Novelia Web: jp / zh / zh-jp / jp-zh */
        var noveliaWebLanguage: String? = null,
        /** Novelia Web: priority / parallel */
        var noveliaWebTranslationMode: String? = null,
        /** Comma-separated engine order, e.g. sakura,gpt,youdao,baidu */
        var noveliaWebEngines: String? = null,
        var noveliaWebShowSource: Boolean = false,

        var openCredits: Int = 0,    // 音频片头（秒）
        var closeCredits: Int = 0,   // 音频片尾（秒）
        var playMode: Int = 0,       // 音频播放模式
        var audioGain: Int = 0       // 音频增益（mB，-6000..6000）

    ) : Parcelable

    class Converters {

        @TypeConverter
        fun readConfigToString(config: ReadConfig?): String = GSON.toJson(config)

        @TypeConverter
        fun stringToReadConfig(json: String?) = GSON.fromJsonObject<ReadConfig>(json).getOrNull()
    }
}

