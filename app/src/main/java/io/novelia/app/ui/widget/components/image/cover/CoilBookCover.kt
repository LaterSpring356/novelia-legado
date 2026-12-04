package io.novelia.app.ui.widget.components.image.cover

import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.withSave
import coil.compose.AsyncImage
import coil.request.ImageRequest
import io.novelia.app.ui.config.coverConfig.CoverConfig
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.theme.warmImageSeedColorFromDrawable
import org.koin.compose.koinInject
import io.novelia.app.model.BookCover as BookCoverModel

private const val SharedCoverRadiusCacheMaxSize = 256
private val sharedCoverRadiusCache = mutableStateMapOf<String, Dp>()

@Composable
fun BookCoverImage(
    name: String?,
    author: String?,
    path: String?,
    modifier: Modifier = Modifier,
    sourceOrigin: String? = null,
    memoryCacheKey: String? = null,
    ignoreUseDefaultCover: Boolean = false,
    showLoadingPlaceholder: Boolean = true,
    /** List covers skip seed extract — bookshelf paint must not stampede quantize. */
    warmSeedColor: Boolean = false,
    contentScale: ContentScale = ContentScale.Crop,
    onLoadFinish: (() -> Unit)? = null,
    onSuccess: (() -> Unit)? = null,
    onError: (() -> Unit)? = null,
    sharedCoverKey: String? = null,
    requestBuilder: ImageRequest.Builder.() -> Unit = {},
    onImageAspectRatio: ((Float) -> Unit)? = null,
) {
    val context = LocalContext.current
    val isNight = LegadoTheme.isDark

    val useDefault = !ignoreUseDefaultCover && CoverConfig.useDefaultCover
    val finalPath = if (useDefault) null else path

    val randomPath = remember(name, author, path, isNight) {
        BookCoverModel.getRandomDefaultPath(
            seed = name ?: author ?: path ?: "",
            isNight = isNight
        )
    }

    val hasCustomDefault = !randomPath.isNullOrBlank()
    var isOnlineCoverLoaded by remember(finalPath) { mutableStateOf(false) }

    LaunchedEffect(finalPath) {
        if (finalPath == null) {
            isOnlineCoverLoaded = false
        }
    }

    Box(modifier = modifier) {
        if (hasCustomDefault && !isOnlineCoverLoaded) {
            AsyncImage(
                model = buildCoverImageRequest(
                    context = context,
                    data = randomPath,
                    sourceOrigin = null,
                    loadOnlyWifi = false,
                    crossfade = showLoadingPlaceholder,
                    memoryCacheKey = randomPath,
                ),
                contentDescription = null,
                imageLoader = koinInject(),
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (finalPath != null) {
            AsyncImage(
                model = buildCoverImageRequest(
                    context = context,
                    data = finalPath,
                    sourceOrigin = sourceOrigin,
                    loadOnlyWifi = CoverConfig.loadCoverOnlyWifi,
                    crossfade = showLoadingPlaceholder,
                    memoryCacheKey = memoryCacheKey ?: finalPath,
                    configure = requestBuilder,
                ),
                contentDescription = null,
                imageLoader = koinInject(),
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { success ->
                    val drawable = success.result.drawable
                    val ratio = drawable.intrinsicWidth.toFloat() / drawable.intrinsicHeight
                    if (ratio.isFinite() && ratio > 0f) {
                        cacheCoverAspectRatio(finalPath, ratio)
                        onImageAspectRatio?.invoke(ratio)
                    }
                    isOnlineCoverLoaded = true
                    // Detail/info opt-in only. Shelf lists used to warm every visible cover
                    // and kept main/Default busy for seconds after first paint.
                    if (warmSeedColor) {
                        warmImageSeedColorFromDrawable(finalPath, success.result.drawable)
                    }
                    onSuccess?.invoke()
                    onLoadFinish?.invoke()
                },
                onError = {
                    cacheCoverAspectRatio(finalPath, null)
                    onImageAspectRatio?.invoke(DefaultCoverAspectRatio)
                    isOnlineCoverLoaded = false
                    onError?.invoke()
                    onLoadFinish?.invoke()
                }
            )
        } else {
            LaunchedEffect(Unit) {
                onLoadFinish?.invoke()
            }
        }
    }
}

// 改成BookCover
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CoilBookCover(
    name: String?,
    author: String?,
    path: String?,
    radius: Dp = 4.dp,
    modifier: Modifier = Modifier.width(64.dp),
    sourceOrigin: String? = null,
    onLoadFinish: (() -> Unit)? = null,
    ignoreUseDefaultCover: Boolean = false,
    showLoadingPlaceholder: Boolean = true,
    /** Detail/info only — list keeps false to avoid scroll quantize stampede. */
    warmSeedColor: Boolean = false,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    sharedCoverKey: String? = null,
    aspectRatio: Float = DefaultCoverAspectRatio,
    onImageAspectRatio: ((Float) -> Unit)? = null,
) {
    val isNight = LegadoTheme.isDark

    val useDefault = !ignoreUseDefaultCover && CoverConfig.useDefaultCover
    val finalPath = if (useDefault) null else path

    val randomPath = remember(name, author, path, isNight) {
        BookCoverModel.getRandomDefaultPath(
            seed = name ?: author ?: path ?: "",
            isNight = isNight
        )
    }

    val hasCustomDefault = !randomPath.isNullOrBlank()
    var isOnlineCoverLoaded by remember(finalPath) { mutableStateOf(false) }

    LaunchedEffect(finalPath) {
        if (finalPath == null) {
            isOnlineCoverLoaded = false
        }
    }

    val shape = rememberSharedCoverTransitionShape(
        sharedCoverKey = sharedCoverKey,
        radius = radius,
        animatedVisibilityScope = animatedVisibilityScope
    )

    Box(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .then(
                with(sharedTransitionScope) {
                    if (this != null && animatedVisibilityScope != null && sharedCoverKey != null) {
                        Modifier.sharedBounds(
                            sharedContentState = rememberSharedContentState(sharedCoverKey),
                            animatedVisibilityScope = animatedVisibilityScope,
                            clipInOverlayDuringTransition = OverlayClip(shape)
                        )
                    } else Modifier
                }
            )
            .then(
                if (CoverConfig.coverShowShadow) {
                    Modifier.shadow(4.dp, shape)
                } else Modifier
            )
            .background(
                if (!hasCustomDefault && !isOnlineCoverLoaded) {
                    LegadoTheme.colorScheme.surfaceContainerLow
                } else Color.Transparent,
                shape
            )
            .clip(shape)
    ) {
        BookCoverImage(
            name = name,
            author = author,
            path = path,
            modifier = Modifier.fillMaxSize(),
            sourceOrigin = sourceOrigin,
            ignoreUseDefaultCover = ignoreUseDefaultCover,
            showLoadingPlaceholder = showLoadingPlaceholder,
            warmSeedColor = warmSeedColor,
            onImageAspectRatio = onImageAspectRatio,
            onSuccess = {
                isOnlineCoverLoaded = true
                onLoadFinish?.invoke()
            },
            onError = {
                isOnlineCoverLoaded = false
                onLoadFinish?.invoke()
            },
            sharedCoverKey = sharedCoverKey
        )

        if (showLoadingPlaceholder && !isOnlineCoverLoaded) {
            if (!hasCustomDefault) {
                Icon(
                    Icons.Default.Book,
                    contentDescription = null,
                    tint = LegadoTheme.colorScheme.secondary,
                    modifier = Modifier
                        .fillMaxSize(0.35f)
                        .align(Alignment.Center)
                )
            }
            CoverTextOverlay(
                name = name,
                author = author,
                isNight = isNight
            )
        }
    }
}


@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun rememberSharedCoverTransitionShape(
    sharedCoverKey: String?,
    radius: Dp,
    animatedVisibilityScope: AnimatedVisibilityScope?
): Shape {
    if (sharedCoverKey == null || animatedVisibilityScope == null) {
        return remember(radius) { RoundedCornerShape(radius) }
    }

    val transition = animatedVisibilityScope.transition
    val startRadius = sharedCoverRadiusCache[sharedCoverKey] ?: radius
    val animatedRadius = transition.animateFloat(
        label = "book-cover-corner-radius"
    ) { state ->
        if (state == EnterExitState.Visible) radius.value else startRadius.value
    }

    LaunchedEffect(
        sharedCoverKey,
        radius,
        transition.currentState,
        transition.targetState
    ) {
        if (
            transition.currentState == EnterExitState.Visible &&
            transition.targetState == EnterExitState.Visible
        ) {
            sharedCoverRadiusCache[sharedCoverKey] = radius
            if (sharedCoverRadiusCache.size > SharedCoverRadiusCacheMaxSize) {
                sharedCoverRadiusCache.keys
                    .firstOrNull { it != sharedCoverKey }
                    ?.let(sharedCoverRadiusCache::remove)
            }
        }
    }

    return remember(animatedRadius, radius) { SharedCoverTransitionShape(animatedRadius) }
}

/**
 * 圆角半径延迟到绘制期才读的 [Shape]，避免动画值进入组合导致每帧重组。
 */
private class SharedCoverTransitionShape(
    private val animatedRadius: State<Float>,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = RoundedCornerShape(animatedRadius.value.dp)
        .createOutline(size, layoutDirection, density)
}

/**
 * Determine if text is primarily Latin-script.
 * Returns true if more than 30% of characters are Latin letters.
 */
private fun isLatinBasedText(text: String?): Boolean {
    if (text.isNullOrBlank()) return false
    val latinRatio = text.count { it in 'A'..'Z' || it in 'a'..'z' }.toFloat() / text.length
    return latinRatio > 0.3f
}

@Composable
private fun CoverTextOverlay(
    name: String?,
    author: String?,
    isNight: Boolean
) {
    val showName = if (isNight) CoverConfig.coverShowNameN else CoverConfig.coverShowName
    val showAuthor = (if (isNight) CoverConfig.coverShowAuthorN else CoverConfig.coverShowAuthor) && showName

    if (!showName && !showAuthor) return

    val secondaryColor = MaterialTheme.colorScheme.secondary.toArgb()
    val textColor = if (CoverConfig.coverDefaultColor) {
        secondaryColor
    } else {
        if (isNight) CoverConfig.coverTextColorN else CoverConfig.coverTextColor
    }
    val shadowColor = if (isNight) CoverConfig.coverShadowColorN else CoverConfig.coverShadowColor
    val configIsHorizontal = CoverConfig.coverInfoOrientation == "1"
    // If text contains Latin letters, force horizontal layout
    val isHorizontal = configIsHorizontal || isLatinBasedText(name)

    // Paints, StaticLayout and per-character positions are built in the cache block so they are
    // rebuilt only when the size or the settings above change, not on every draw pass.
    val showShadow = CoverConfig.coverShowShadow
    val showStroke = CoverConfig.coverShowStroke
    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val viewWidth = size.width
                val viewHeight = size.height
                if (viewWidth <= 0f || viewHeight <= 0f) {
                    return@drawWithCache onDrawBehind { }
                }

                val namePaint = if (showName && !name.isNullOrBlank()) {
                    Paint().apply {
                        isAntiAlias = true
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.DEFAULT_BOLD
                        textSize = viewWidth / 8f
                        color = textColor
                        if (showShadow) {
                            setShadowLayer(4f, 2f, 2f, shadowColor)
                        }
                    }
                } else null

                val nameMaxWidth = (viewWidth * 0.8f).toInt().coerceAtLeast(1)
                val nameTextPaint = if (namePaint != null && isHorizontal) {
                    TextPaint(namePaint).apply { textAlign = Paint.Align.LEFT }
                } else null
                val nameLayout = if (nameTextPaint != null && name != null) {
                    StaticLayout.Builder
                        .obtain(name, 0, name.length, nameTextPaint, nameMaxWidth)
                        .setAlignment(Layout.Alignment.ALIGN_CENTER)
                        .setMaxLines(3)
                        .setEllipsize(TextUtils.TruncateAt.END)
                        .build()
                } else null
                val nameLayoutX = (viewWidth - nameMaxWidth) / 2f
                val nameLayoutY = viewHeight * 0.08f

                val nameStrokePaint =
                    if (namePaint != null && !isHorizontal && showStroke) {
                        Paint(namePaint).apply {
                            color = Color.White.toArgb()
                            style = Paint.Style.STROKE
                            strokeWidth = namePaint.textSize / 10
                            clearShadowLayer()
                        }
                    } else null
                val nameCharDraws = if (namePaint != null && name != null && !isHorizontal) {
                    val charHeight = namePaint.fontMetrics.let { it.bottom - it.top }
                    var startX = viewWidth * 0.16f
                    var startY = viewHeight * 0.16f
                    name.map { char ->
                        val draw = Triple(char.toString(), startX, startY)
                        startY += charHeight
                        if (startY > viewHeight * 0.8f) {
                            startX += namePaint.textSize * 1.2f
                            startY = viewHeight * 0.2f
                        }
                        draw
                    }
                } else emptyList()

                val authorPaint = if (showAuthor && !author.isNullOrBlank()) {
                    Paint().apply {
                        isAntiAlias = true
                        textAlign = Paint.Align.CENTER
                        textSize = viewWidth / 12f
                        color = textColor
                        if (showShadow) {
                            setShadowLayer(4f, 1f, 1f, shadowColor)
                        }
                    }
                } else null

                val authorText = if (authorPaint != null && author != null && isHorizontal) {
                    TextUtils.ellipsize(
                        author,
                        TextPaint(authorPaint),
                        viewWidth * 0.9f,
                        TextUtils.TruncateAt.END
                    ).toString()
                } else null
                val authorStrokePaint =
                    if (authorPaint != null && isHorizontal && showStroke) {
                        Paint(authorPaint).apply {
                            color = Color.White.toArgb()
                            style = Paint.Style.STROKE
                            strokeWidth = authorPaint.textSize / 10
                            clearShadowLayer()
                        }
                    } else null
                val authorCharDraws = if (authorPaint != null && author != null && !isHorizontal) {
                    val charHeight = authorPaint.fontMetrics.let { it.bottom - it.top }
                    val startX = viewWidth * 0.84f
                    var startY = (viewHeight * 0.16f - (author.length * charHeight))
                        .coerceAtLeast(viewHeight * 0.2f)
                    author.map { char ->
                        val draw = Triple(char.toString(), startX, startY)
                        startY += charHeight
                        draw
                    }
                } else emptyList()

                onDrawBehind {
                    drawIntoCanvas { canvas ->
                        val nativeCanvas = canvas.nativeCanvas

                        if (nameLayout != null && nameTextPaint != null) {
                            nativeCanvas.withSave {
                                translate(nameLayoutX, nameLayoutY)
                                if (showStroke) {
                                    nameTextPaint.style = Paint.Style.STROKE
                                    nameTextPaint.strokeWidth = nameTextPaint.textSize / 12
                                    val originalColor = nameTextPaint.color
                                    nameTextPaint.color = Color.White.toArgb()
                                    nameTextPaint.clearShadowLayer()
                                    nameLayout.draw(this)
                                    nameTextPaint.style = Paint.Style.FILL
                                    nameTextPaint.color = originalColor
                                    if (showShadow) {
                                        nameTextPaint.setShadowLayer(4f, 2f, 2f, shadowColor)
                                    }
                                }
                                nameLayout.draw(this)
                            }
                        } else if (namePaint != null) {
                            nameCharDraws.forEach { (text, x, y) ->
                                if (nameStrokePaint != null) {
                                    nativeCanvas.drawText(text, x, y, nameStrokePaint)
                                }
                                nativeCanvas.drawText(text, x, y, namePaint)
                            }
                        }

                        if (authorPaint != null) {
                            if (authorText != null) {
                                if (authorStrokePaint != null) {
                                    nativeCanvas.drawText(
                                        authorText,
                                        viewWidth / 2,
                                        viewHeight * 0.75f,
                                        authorStrokePaint
                                    )
                                }
                                nativeCanvas.drawText(
                                    authorText,
                                    viewWidth / 2,
                                    viewHeight * 0.75f,
                                    authorPaint
                                )
                            } else {
                                authorCharDraws.forEach { (text, x, y) ->
                                    nativeCanvas.drawText(text, x, y, authorPaint)
                                }
                            }
                        }
                    }
                }
            }
    )
}

