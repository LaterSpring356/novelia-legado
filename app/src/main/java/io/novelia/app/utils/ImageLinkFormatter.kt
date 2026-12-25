package io.novelia.app.utils

/**
 * 把正文中各种形式的图片链接统一成 `<img src="...">`。
 *
 * 阅读器排版只认 [io.novelia.app.constant.AppPattern.imgPattern]（即 `<img src="...">`），
 * 裸链接、Markdown、BBCode 等写法若不先归一化，就会被当成普通文字排版。
 */
object ImageLinkFormatter {

    private const val IMG_EXT =
        "apng|avif|bmp|cur|dib|gif|heic|heif|ico|jfif|jpe|jpeg|jpg|jxl|pjpeg|pjp|png|svg|svgz|tif|tiff|webp"

    // URL 终止字符：只放标点和引号，不能放"."，否则会截断域名和扩展名
    private const val URL_STOP = "\\s<>\"'`（）)，。；：！？、【】《》「」"

    // 扩展名之后必须是结尾、查询串或终止字符，避免把 a.png.html 误判成图片
    private const val IMG_BOUNDARY = "(?=[?#]|\\z|[$URL_STOP])"

    private const val HOLDER_PREFIX = "[[imgholder"
    private const val HOLDER_SUFFIX = "]]"

    private val imgTagRegex = Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE)

    private val useHtmlRegex = Regex(
        "<usehtml>.*?</usehtml>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val markdownImgRegex =
        Regex("!\\[[^\\]]*\\]\\(\\s*<?([^)\\s>\"']+)>?(?:\\s+\"[^\"]*\")?\\s*\\)")

    private val bbCodeImgRegex =
        Regex("\\[img\\]\\s*([^\\[\\]]+?)\\s*\\[/img\\]", RegexOption.IGNORE_CASE)

    private val markedImgRegex = Regex(
        "<(?:图片|圖片)>\\s*((?:(?:https?:)?//)[^$URL_STOP]+)",
        RegexOption.IGNORE_CASE
    )

    private val anchorImgRegex = Regex(
        "<a\\b[^>]*\\shref\\s*=\\s*['\"]([^'\"]+)['\"][^>]*>[^<]*</a>",
        RegexOption.IGNORE_CASE
    )

    private val bareUrlRegex = Regex(
        "(?:(?:https?:)?//[^$URL_STOP]+)" +
            "|(?:data:image/[a-z0-9.+-]+;base64,[A-Za-z0-9+/=]+)",
        RegexOption.IGNORE_CASE
    )

    private val imageQueryRegex = Regex(
        "[?&](?:format|fm|type|ext|mime)=(?:image/)?(?:$IMG_EXT)(?:[&#]|\\z)",
        RegexOption.IGNORE_CASE
    )

    private val imageExtRegex = Regex("\\.(?:$IMG_EXT)(?:[?#]|\\z)", RegexOption.IGNORE_CASE)

    /**
     * @param baseUrl 章节地址，用于把相对链接补全成绝对链接；本地书籍传 md5 等无效值时会原样返回
     */
    fun format(content: String, baseUrl: String? = null): String {
        if (!content.contains("//")
            && !content.contains("data:image", true)
            && !content.contains("[img", true)
            && !content.contains("![")
        ) {
            return content
        }
        val holders = ArrayList<String>()
        var text = mask(content, holders)
        text = markdownImgRegex.replace(text) {
            holder(holders, imgTag(absolute(baseUrl, it.groupValues[1])))
        }
        text = bbCodeImgRegex.replace(text) {
            holder(holders, imgTag(absolute(baseUrl, it.groupValues[1])))
        }
        text = markedImgRegex.replace(text) {
            holder(holders, imgTag(absolute(baseUrl, it.groupValues[1])))
        }
        text = anchorImgRegex.replace(text) { match ->
            val href = match.groupValues[1]
            if (isImageUrl(href)) {
                holder(holders, imgTag(absolute(baseUrl, href)))
            } else {
                match.value
            }
        }
        // 上面几步生成的 img 标签里同样含图片链接，先保护起来再扫裸链接
        text = mask(text, holders)
        text = bareUrlRegex.replace(text) {
            if (isImageUrl(it.value)) {
                holder(holders, imgTag(absolute(baseUrl, it.value)))
            } else {
                it.value
            }
        }
        return unmask(text, holders)
    }

    private fun isImageUrl(url: String): Boolean {
        return url.startsWith("data:image/", true) ||
            imageExtRegex.containsMatchIn(url) ||
            imageQueryRegex.containsMatchIn(url)
    }

    private fun absolute(baseUrl: String?, src: String): String {
        if (baseUrl.isNullOrBlank() || !baseUrl.startsWith("http", true)) return src
        return NetworkUtils.getAbsoluteURL(baseUrl, src)
    }

    private fun imgTag(src: String) = "<img src=\"$src\">"

    private fun mask(text: String, holders: MutableList<String>): String {
        var result = imgTagRegex.replace(text) { holder(holders, it.value) }
        result = useHtmlRegex.replace(result) { holder(holders, it.value) }
        return result
    }

    private fun unmask(text: String, holders: List<String>): String {
        var result = text
        // 倒序还原：外层占位符（usehtml）的内容里嵌着内层占位符
        for (index in holders.lastIndex downTo 0) {
            result = result.replace(holder(index), holders[index])
        }
        return result
    }

    private fun holder(holders: MutableList<String>, value: String): String {
        holders.add(value)
        return holder(holders.lastIndex)
    }

    private fun holder(index: Int) = "$HOLDER_PREFIX$index$HOLDER_SUFFIX"
}
