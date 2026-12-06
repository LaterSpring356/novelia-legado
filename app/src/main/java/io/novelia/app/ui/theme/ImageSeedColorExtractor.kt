package io.novelia.app.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import android.util.LruCache
import io.novelia.app.BuildConfig
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.scale
import coil.ImageLoader
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Precision
import coil.size.Size
import com.materialkolor.quantize.QuantizerCelebi
import com.materialkolor.score.Score
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/** Decode target for Coil re-fetch path only; quantize further shrinks to [IMAGE_QUANTIZE_BITMAP_MAX_SIZE]. */
private const val IMAGE_COLOR_EXTRACT_SIZE_PX = 64
private const val IMAGE_QUANTIZE_BITMAP_MAX_SIZE = 32
private const val IMAGE_MAX_QUANTIZE_COLORS = 16
private const val IMAGE_FALLBACK_SEED_COLOR = 0xFF4285F4.toInt()
private const val IMAGE_SEED_COLOR_CACHE_SIZE = 128

/** Cover path → seed ARGB. Shared by list warm-up and book-info theme. */
private val imageSeedColorCache = object : LruCache<String, Int>(IMAGE_SEED_COLOR_CACHE_SIZE) {}

/** Notifies compose when an external warm-up (list cover / VM / memory) finishes. */
private val imageSeedColorUpdates = MutableSharedFlow<String>(
    extraBufferCapacity = 64,
    onBufferOverflow = BufferOverflow.DROP_OLDEST,
)

/** In-flight extracts keyed by cover path — list / detail / VM share one job. */
private val imageSeedColorInFlight =
    ConcurrentHashMap<String, CompletableDeferred<Color?>>()

/**
 * Small pool: detail prewarm + cover-success warm can overlap for different books
 * without stampeding Default during shelf scroll (list keeps warmSeedColor=false).
 */
private val imageSeedColorDispatcher =
    Executors.newFixedThreadPool(2) { r ->
        Thread(r, "image-seed-color").apply { isDaemon = true }
    }.asCoroutineDispatcher()

private val imageSeedColorScope = CoroutineScope(SupervisorJob() + imageSeedColorDispatcher)

private fun seedColorCacheKey(data: Any?): String? {
    val key = data?.toString()?.takeIf { it.isNotBlank() && it != "use_default_cover" }
    if (BuildConfig.DEBUG) {
        Log.d("WenkuSeedDiag", "seedColorCacheKey: data=${data?.toString()?.take(120)}, key=$key")
    }
    return key
}

fun cachedImageSeedColor(data: Any?): Color? {
    val cacheKey = seedColorCacheKey(data) ?: return null
    val argb = imageSeedColorCache.get(cacheKey) ?: return null
    return Color(argb)
}

private fun putCachedImageSeedColor(cacheKey: String, color: Color) {
    imageSeedColorCache.put(cacheKey, color.toArgb())
    imageSeedColorUpdates.tryEmit(cacheKey)
    // Unblock any Coil prewarm still awaiting the same cover.
    imageSeedColorInFlight[cacheKey]?.complete(color)
}

/**
 * Single-flight gate: concurrent warm/extract for the same cover share one result.
 */
private suspend fun withSeedColorInFlight(
    cacheKey: String,
    block: suspend () -> Color?,
): Color? {
    imageSeedColorCache.get(cacheKey)?.let { return Color(it) }

    val created = CompletableDeferred<Color?>()
    val existing = imageSeedColorInFlight.putIfAbsent(cacheKey, created)
    if (existing != null) {
        return existing.await()
    }

    return try {
        // Drawable / memory path may have filled cache while we registered.
        imageSeedColorCache.get(cacheKey)?.let { argb ->
            val color = Color(argb)
            created.complete(color)
            return color
        }
        val color = block()
        // Drawable warm may have completed [created] and filled cache during block().
        val resolved = color
            ?: imageSeedColorCache.get(cacheKey)?.let { Color(it) }
        if (resolved != null && color != null) {
            putCachedImageSeedColor(cacheKey, resolved)
        } else if (resolved != null) {
            // Cache already filled by drawable/memory; still notify awaiters.
            created.complete(resolved)
            return resolved
        }
        created.complete(resolved)
        resolved
    } catch (t: Throwable) {
        created.complete(null)
        throw t
    } finally {
        imageSeedColorInFlight.remove(cacheKey, created)
    }
}

/**
 * Instant path: cover already painted in Coil memory (list → detail click).
 * Safe on main: quantize is on a ~32px bitmap. Does not recycle memory-cache bitmaps.
 *
 * @return seed color if memory hit / already cached; null if cover not in memory yet.
 */
fun tryWarmImageSeedColorFromMemoryCache(
    imageLoader: ImageLoader,
    data: Any?,
): Color? {
    val cacheKey = seedColorCacheKey(data) ?: return null
    imageSeedColorCache.get(cacheKey)?.let {
        if (BuildConfig.DEBUG) Log.d("WenkuSeedDiag", "tryWarm: cache hit key=$cacheKey")
        return Color(it)
    }

    val bitmap = imageLoader.memoryCache?.get(MemoryCache.Key(cacheKey))?.bitmap
    if (BuildConfig.DEBUG) {
        Log.d("WenkuSeedDiag", "tryWarm: key=$cacheKey, memBitmap=${bitmap != null}")
    }
    if (bitmap == null) return null

    return runCatching {
        val color = Color(bitmap.extractSeedColor())
        putCachedImageSeedColor(cacheKey, color)
        color
    }.getOrNull()
}

/**
 * Warm seed color from an already-decoded cover drawable (detail AsyncImage success).
 * Always runs even if Coil prewarm is in-flight — drawable is faster than a second decode.
 */
fun warmImageSeedColorFromDrawable(data: Any?, drawable: Drawable) {
    val cacheKey = seedColorCacheKey(data) ?: return
    if (imageSeedColorCache.get(cacheKey) != null) return

    val bitmap = runCatching { drawable.toSafeBitmap(IMAGE_COLOR_EXTRACT_SIZE_PX) }.getOrNull()
        ?: return

    imageSeedColorScope.launch {
        runCatching {
            if (imageSeedColorCache.get(cacheKey) != null) return@runCatching
            val color = Color(bitmap.extractSeedColor())
            putCachedImageSeedColor(cacheKey, color)
        }
    }
}

/**
 * Fire-and-forget prewarm (BookInfoViewModel as soon as coverPath is known).
 * Prefers Coil memory (list already loaded cover) before a network/disk re-decode.
 */
fun prewarmImageSeedColor(
    imageLoader: ImageLoader,
    context: Context,
    data: Any?,
    configureRequest: ImageRequest.Builder.() -> Unit = {},
) {
    val cacheKey = seedColorCacheKey(data) ?: run {
        if (BuildConfig.DEBUG) Log.d("WenkuSeedDiag", "prewarm: skip null key, data=${data?.toString()?.take(120)}")
        return
    }
    val coverData = data ?: return
    if (imageSeedColorCache.get(cacheKey) != null) {
        if (BuildConfig.DEBUG) Log.d("WenkuSeedDiag", "prewarm: cache hit key=$cacheKey")
        return
    }
    if (tryWarmImageSeedColorFromMemoryCache(imageLoader, coverData) != null) {
        if (BuildConfig.DEBUG) Log.d("WenkuSeedDiag", "prewarm: mem hit key=$cacheKey")
        return
    }
    if (imageSeedColorInFlight.containsKey(cacheKey)) {
        if (BuildConfig.DEBUG) Log.d("WenkuSeedDiag", "prewarm: in-flight skip key=$cacheKey")
        return
    }
    if (BuildConfig.DEBUG) Log.d("WenkuSeedDiag", "prewarm: launch extract key=$cacheKey data=${coverData.toString().take(120)}")

    imageSeedColorScope.launch {
        runCatching {
            imageLoader.extractSeedColor(
                context = context,
                data = coverData,
                configureRequest = configureRequest,
            )
        }.onFailure {
            if (BuildConfig.DEBUG) Log.d("WenkuSeedDiag", "prewarm: extract FAILED key=$cacheKey err=${it.message}")
        }.onSuccess {
            if (BuildConfig.DEBUG) Log.d("WenkuSeedDiag", "prewarm: extract done key=$cacheKey color=$it")
        }
    }
}

suspend fun ImageLoader.extractSeedColor(
    context: Context,
    data: Any,
    configureRequest: ImageRequest.Builder.() -> Unit = {},
): Color? {
    val cacheKey = seedColorCacheKey(data)
        ?: return extractSeedColorUncached(context, data, configureRequest)

    tryWarmImageSeedColorFromMemoryCache(this, data)?.let { return it }

    return withSeedColorInFlight(cacheKey) {
        extractSeedColorUncached(context, data, configureRequest)
    }
}

private suspend fun ImageLoader.extractSeedColorUncached(
    context: Context,
    data: Any,
    configureRequest: ImageRequest.Builder.() -> Unit,
): Color? {
    // Another path may have finished while we waited for the worker.
    val cacheKey = seedColorCacheKey(data)
    if (cacheKey != null && imageSeedColorCache.get(cacheKey) != null) {
        return Color(imageSeedColorCache.get(cacheKey)!!)
    }

    val request = ImageRequest.Builder(context)
        .data(data)
        .allowHardware(false)
        // Reuse list/detail decoded covers instead of forcing a precise re-decode.
        .precision(Precision.INEXACT)
        .size(Size(IMAGE_COLOR_EXTRACT_SIZE_PX, IMAGE_COLOR_EXTRACT_SIZE_PX))
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .apply(configureRequest)
        .build()

    if (BuildConfig.DEBUG) {
        Log.d("WenkuSeedDiag", "extractUncached: key=$cacheKey data=${data.toString().take(120)} request=${request.data}")
    }

    val result = withContext(Dispatchers.IO) {
        execute(request)
    }

    if (BuildConfig.DEBUG) {
        Log.d(
            "WenkuSeedDiag",
            "extractUncached: result key=$cacheKey is=${result::class.simpleName} " +
                "drawable=${(result as? SuccessResult)?.drawable != null} " +
                "memKey=${(result as? SuccessResult)?.memoryCacheKey}"
        )
    }

    val successResult = result as? SuccessResult ?: run {
        if (BuildConfig.DEBUG) Log.d("WenkuSeedDiag", "extractUncached: NOT SuccessResult key=$cacheKey")
        return null
    }

    return withContext(imageSeedColorDispatcher) {
        if (cacheKey != null && imageSeedColorCache.get(cacheKey) != null) {
            return@withContext Color(imageSeedColorCache.get(cacheKey)!!)
        }
        val bitmap = successResult.drawable.toSafeBitmap(IMAGE_COLOR_EXTRACT_SIZE_PX)
        val argb = bitmap.extractSeedColor()
        if (BuildConfig.DEBUG) Log.d("WenkuSeedDiag", "extractUncached: quantize done key=$cacheKey argb=0x${argb.toString(16)}")
        Color(argb)
    }
}
@Composable
fun rememberImageSeedColor(
    imageLoader: ImageLoader,
    data: Any?,
    requestKey: Any? = data,
    configureRequest: ImageRequest.Builder.() -> Unit = {},
): Color? {
    val context = LocalContext.current
    val cacheKey = seedColorCacheKey(data)
    var seedColor by remember(requestKey) {
        // Hit process cache, or Coil memory from the list cover painted before navigate.
        mutableStateOf(
            cachedImageSeedColor(data)
                ?: data?.let { tryWarmImageSeedColorFromMemoryCache(imageLoader, it) },
        )
    }

    LaunchedEffect(imageLoader, requestKey) {
        if (data == null || cacheKey == null) {
            seedColor = null
            return@LaunchedEffect
        }

        cachedImageSeedColor(data)?.let { seedColor = it }
        if (seedColor == null) {
            tryWarmImageSeedColorFromMemoryCache(imageLoader, data)?.let { seedColor = it }
        }

        // Cover-success / VM warm-ups that finish after first composition.
        launch {
            imageSeedColorUpdates.collect { key ->
                if (key == cacheKey) {
                    cachedImageSeedColor(data)?.let { seedColor = it }
                }
            }
        }

        if (seedColor != null) return@LaunchedEffect

        val extracted = imageLoader.extractSeedColor(
            context = context,
            data = data,
            configureRequest = configureRequest,
        )
        seedColor = extracted ?: cachedImageSeedColor(data)
    }
    return seedColor
}

internal fun Bitmap.extractSeedColor(
    maxColors: Int = IMAGE_MAX_QUANTIZE_COLORS,
    fallbackColorArgb: Int = IMAGE_FALLBACK_SEED_COLOR,
): Int {
    val software = if (config == Bitmap.Config.HARDWARE) {
        copy(Bitmap.Config.ARGB_8888, false) ?: return fallbackColorArgb
    } else {
        this
    }

    val needsScaling =
        software.width > IMAGE_QUANTIZE_BITMAP_MAX_SIZE ||
            software.height > IMAGE_QUANTIZE_BITMAP_MAX_SIZE

    val scaledBitmap = if (needsScaling) {
        val scale = minOf(
            IMAGE_QUANTIZE_BITMAP_MAX_SIZE.toFloat() / software.width,
            IMAGE_QUANTIZE_BITMAP_MAX_SIZE.toFloat() / software.height
        )
        software.scale(
            (software.width * scale).toInt().coerceAtLeast(1),
            (software.height * scale).toInt().coerceAtLeast(1)
        )
    } else {
        software
    }

    return try {
        val pixels = IntArray(scaledBitmap.width * scaledBitmap.height)
        scaledBitmap.getPixels(
            pixels,
            0,
            scaledBitmap.width,
            0,
            0,
            scaledBitmap.width,
            scaledBitmap.height
        )

        val quantized = QuantizerCelebi.quantize(pixels, maxColors)
        Score.score(quantized, 1, fallbackColorArgb, true).first()
    } finally {
        if (scaledBitmap !== software) {
            scaledBitmap.recycle()
        }
        if (software !== this) {
            software.recycle()
        }
    }
}

internal fun Drawable.toSafeBitmap(maxSizePx: Int): Bitmap {
    if (this is BitmapDrawable && bitmap != null) {
        var rawBitmap = bitmap
        if (rawBitmap.config == Bitmap.Config.HARDWARE) {
            rawBitmap = rawBitmap.copy(Bitmap.Config.ARGB_8888, false) ?: rawBitmap
        }
        if (rawBitmap.width <= maxSizePx && rawBitmap.height <= maxSizePx) {
            return rawBitmap
        }

        val scale = minOf(
            1f,
            maxSizePx.toFloat() / rawBitmap.width,
            maxSizePx.toFloat() / rawBitmap.height
        )
        return rawBitmap.scale(
            (rawBitmap.width * scale).toInt().coerceAtLeast(1),
            (rawBitmap.height * scale).toInt().coerceAtLeast(1)
        )
    }

    val rawWidth = intrinsicWidth.takeIf { it > 0 } ?: maxSizePx
    val rawHeight = intrinsicHeight.takeIf { it > 0 } ?: maxSizePx
    val scale = minOf(1f, maxSizePx.toFloat() / rawWidth, maxSizePx.toFloat() / rawHeight)

    return toBitmap(
        width = (rawWidth * scale).toInt().coerceAtLeast(1),
        height = (rawHeight * scale).toInt().coerceAtLeast(1)
    )
}
