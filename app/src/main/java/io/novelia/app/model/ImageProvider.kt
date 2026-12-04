package io.novelia.app.model

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Size
import androidx.collection.LruCache
import io.novelia.app.R
import io.novelia.app.constant.AppLog.putDebug
import io.novelia.app.constant.AppPattern
import io.novelia.app.data.entities.Book
import io.novelia.app.exception.NoStackTraceException
import io.novelia.app.help.book.BookHelp
import io.novelia.app.help.book.isEpub
import io.novelia.app.help.book.isMobi
import io.novelia.app.help.book.isPdf
import io.novelia.app.help.config.AppConfig
import io.novelia.app.model.localBook.EpubFile
import io.novelia.app.model.localBook.MobiFile
import io.novelia.app.model.analyzeRule.AnalyzeUrl.Companion.paramPattern
import io.novelia.app.model.localBook.PdfFile
import io.novelia.app.utils.BitmapUtils
import io.novelia.app.utils.FileUtils
import io.novelia.app.utils.SvgUtils
import io.novelia.app.utils.toastOnUi
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext
import splitties.init.appCtx
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

object ImageProvider {

    private val errorBitmap: Bitmap by lazy {
        BitmapFactory.decodeResource(appCtx.resources, R.drawable.image_loading_error)
    }

    /**
     * 缓存bitmap LruCache实现
     * filePath bitmap
     */
    private const val M = 1024 * 1024
    val cacheSize: Int
        get() {
            if (AppConfig.bitmapCacheSize !in 1..<2048) {
                AppConfig.bitmapCacheSize = 50
            }
            return AppConfig.bitmapCacheSize * M
        }

    val bitmapLruCache = BitmapLruCache()

    class BitmapLruCache : LruCache<String, Bitmap>(cacheSize) {

        private var removeCount = 0

        val count get() = putCount() + createCount() - evictionCount() - removeCount

        override fun sizeOf(key: String, value: Bitmap): Int {
            return value.byteCount
        }

        override fun entryRemoved(
            evicted: Boolean,
            key: String,
            oldValue: Bitmap,
            newValue: Bitmap?
        ) {
            if (!evicted) {
                synchronized(this) {
                    removeCount++
                }
            }
            // 移除 oldValue.recycle()。
            // 在 Android 8.0+ 像素内存由 GC 自动管理，手动回收容易导致 Canvas 绘制时崩溃。
            // 特别是在阅读页返回书架时，DisplayList 可能仍持有 Bitmap 引用。
        }

    }

    fun put(key: String, bitmap: Bitmap) {
        ensureLruCacheSize(bitmap)
        bitmapLruCache.put(key, bitmap)
    }

    fun get(key: String): Bitmap? {
        val bitmap = bitmapLruCache[key] ?: return null
        if (bitmap.isRecycled) {
            bitmapLruCache.remove(key)
            return null
        }
        return bitmap
    }

    fun remove(key: String): Bitmap? {
        return bitmapLruCache.remove(key)
    }

    private fun getNotRecycled(key: String): Bitmap? {
        val bitmap = bitmapLruCache[key] ?: return null
        if (bitmap.isRecycled) {
            bitmapLruCache.remove(key)
            return null
        }
        return bitmap
    }

    private fun ensureLruCacheSize(bitmap: Bitmap) {
        val lruMaxSize = bitmapLruCache.maxSize()
        val lruSize = bitmapLruCache.size()
        val byteCount = bitmap.byteCount
        val size = if (byteCount > lruMaxSize) {
            min(256 * M, (byteCount * 1.3).toInt())
        } else if (lruSize + byteCount > lruMaxSize && bitmapLruCache.count < 5) {
            min(256 * M, (lruSize + byteCount * 1.3).toInt())
        } else {
            lruMaxSize
        }
        if (size > lruMaxSize) {
            bitmapLruCache.resize(size)
        }
    }

    /**
     *缓存网络图片和epub图片
     */
    suspend fun cacheImage(
        book: Book,
        src: String
    ): File {
        return withContext(IO) {
            val vFile = BookHelp.getImage(book, src)
            if (!BookHelp.isImageExist(book, src)) {
                val inputStream = when {
                    book.isEpub -> EpubFile.getImage(book, src)
                    book.isPdf -> PdfFile.getImage(book, src)
                    book.isMobi -> MobiFile.getImage(book, src)
                    else -> {
                        BookHelp.saveImage(book, src)
                        null
                    }
                }
                inputStream?.use { input ->
                    val newFile = FileUtils.createFileIfNotExist(vFile.absolutePath)
                    FileOutputStream(newFile).use { output ->
                        input.copyTo(output)
                    }
                }
            }
            return@withContext vFile
        }
    }

    /**
     * 从 data URI 本身探测内在尺寸，不依赖磁盘缓存。
     *
     * 首次分页时图片文件可能尚未落盘或被并发取消写坏，而 SVG 的
     * `width`/`height`/`viewBox` 就在 src 里。先剥掉图片选项 `,{"style":"FULL"}`。
     */
    fun dataUriImageSize(src: String): Size? {
        val matcher = paramPattern.matcher(src)
        val optionStart = if (matcher.find()) matcher.start() else src.length
        val encoded = AppPattern.dataUriRegex.find(src.substring(0, optionStart).trim())
            ?.groupValues?.getOrNull(1)?.takeIf(String::isNotEmpty) ?: return null
        val bytes = runCatching {
            Base64.decode(encoded, Base64.DEFAULT)
        }.getOrNull() ?: return null
        val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, op)
        if (op.outWidth > 0 && op.outHeight > 0) {
            return Size(op.outWidth, op.outHeight)
        }
        return SvgUtils.getSize(bytes.inputStream())
            ?.takeIf { it.width > 0 && it.height > 0 }
    }

    /**
     * 获取图片宽高；探测失败返回 null，不用错误占位图的尺寸冒充真实比例。
     */
    suspend fun getImageSizeOrNull(
        book: Book,
        src: String
    ): Size? {
        val file = cacheImage(book, src)
        val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, op)
        if (op.outWidth > 0 && op.outHeight > 0) {
            return Size(op.outWidth, op.outHeight)
        }
        SvgUtils.getSize(file.absolutePath)
            ?.takeIf { it.width > 0 && it.height > 0 }
            ?.let { return it }
        dataUriImageSize(src)?.let { return it }
        putDebug("ImageProvider: $src Unsupported image type")
        return null
    }

    /**
     * 兼容旧 View 排版的非空尺寸契约；Compose 排版优先使用 [getImageSizeOrNull]。
     */
    suspend fun getImageSize(
        book: Book,
        src: String
    ): Size = getImageSizeOrNull(book, src)
        ?: Size(errorBitmap.width, errorBitmap.height)

    /**
     *获取bitmap 使用LruCache缓存
     */
    fun getImage(
        book: Book,
        src: String,
        width: Int,
        height: Int? = null
    ): Bitmap {
        //src为空白时 可能被净化替换掉了 或者规则失效
        if (book.getUseReplaceRule() && src.isBlank()) {
            book.setUseReplaceRule(false)
            appCtx.toastOnUi(R.string.error_image_url_empty)
        }
        val vFile = BookHelp.getImage(book, src)
        if (!vFile.exists()) return errorBitmap
        //epub文件提供图片链接是相对链接，同时阅读多个epub文件，缓存命中错误
        //bitmapLruCache的key同一改成缓存文件的路径
        val cacheBitmap = getNotRecycled(vFile.absolutePath)
        if (cacheBitmap != null) return cacheBitmap
        return kotlin.runCatching {
            val bitmap = BitmapUtils.decodeBitmap(vFile.absolutePath, width, height)
                ?: SvgUtils.createBitmap(vFile.absolutePath, width, height)
                ?: throw NoStackTraceException(appCtx.getString(R.string.error_decode_bitmap))
            put(vFile.absolutePath, bitmap)
            bitmap
        }.onFailure {
            //错误图片占位,防止重复获取
            put(vFile.absolutePath, errorBitmap)
        }.getOrDefault(errorBitmap)
    }

    suspend fun clear() {
        withContext(IO) {
            bitmapLruCache.evictAll()
        }
    }

}

