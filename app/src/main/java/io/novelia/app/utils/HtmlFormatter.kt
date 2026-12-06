package io.novelia.app.utils

import io.novelia.app.model.analyzeRule.AnalyzeUrl
import org.jsoup.Jsoup
import java.net.URL
import java.util.regex.Pattern

@Suppress("RegExpRedundantEscape")
object HtmlFormatter {
    private val nbspRegex = "(&nbsp;)+".toRegex()
    private val espRegex = "(&ensp;|&emsp;)".toRegex()
    private val noPrintRegex = "(&thinsp;|&zwnj;|&zwj;|\u2009|\u200C|\u200D)".toRegex()
    private val wrapHtmlRegex = "</?(?:div|p|br|hr|h\\d|article|dd|dl)[^>]*>".toRegex()
    private val commentRegex = "<!--[^>]*-->".toRegex() //注释
    private val notImgHtmlRegex = "</?(?!img)[a-zA-Z]+(?=[ >])[^<>]*>".toRegex()
    private val otherHtmlRegex = "</?[a-zA-Z]+(?=[ >])[^<>]*>".toRegex()

    // 字数统计专用：正文里携带的图片 Base64/SVG 源码不能计入字数。
    // 容器型媒体标签整体连内容一起删除(base64、SVG 路径数据都藏在标签内部)
    private val mediaBlockRegex = Regex(
        "(?is)<(script|style|svg|math|video|audio|canvas|picture|iframe|object|embed|figure|template)\\b[^>]*>.*?</\\1\\s*>"
    )
    // 未闭合的 <svg>(后面没有 </svg>): 删到结尾, 避免剩余矢量数据被当成正文
    private val unclosedSvgRegex = Regex("(?is)<svg\\b[^>]*>[\\s\\S]*$")
    // 自闭合/空元素标签(img 的 src 里就是整段 data:image;base64)
    private val voidMediaRegex = Regex(
        "(?is)<(?:img|br|hr|input|source|track|area|col|link|meta)\\b[^>]*/?>"
    )
    // 散落在属性之外的 data: URI 与 XML 声明/doctype
    private val dataUriRegex = Regex(
        "(?i)['\"(]?data:[a-z0-9.+-]+/[a-z0-9.+,-]+(?:;[a-z0-9.+-]+)?(?:;base64)?[^\\s'\"<>)]*['\")]?"
    )
    private val xmlDeclRegex = Regex("(?is)<\\?[\\s\\S]*?\\?>|<!doctype[^>]*>")
    // Markdown 图片/链接语法 ![alt](url)
    private val markdownMediaRegex = Regex("!\\[[^\\]]*\\]\\([^)]*\\)")
    private val formatImagePattern = Pattern.compile(
        "<img[^>]*\\ssrc\\s*=\\s*['\"]([^'\"{>]*\\{(?:[^{}]|\\{[^}>]+\\})+\\})['\"][^>]*>|<img[^>]*\\s(?:data-src|src)\\s*=\\s*['\"]([^'\">]+)['\"][^>]*>|<img[^>]*\\sdata-[^=>]*=\\s*['\"]([^'\">]*)['\"][^>]*>",
        Pattern.CASE_INSENSITIVE
    )
    private val indent1Regex = "\\s*\\n+\\s*".toRegex()
    private val indent2Regex = "^[\\n\\s]+".toRegex()
    private val lastRegex = "[\\n\\s]+$".toRegex()

    fun format(html: String?, otherRegex: Regex = otherHtmlRegex): String {
        html ?: return ""
        return html.replace(nbspRegex, " ")
            .replace(espRegex, " ")
            .replace(noPrintRegex, "")
            .replace(wrapHtmlRegex, "\n")
            .replace(commentRegex, "")
            .replace(otherRegex, "")
            .replace(indent1Regex, "\n　　")
            .replace(indent2Regex, "　　")
            .replace(lastRegex, "")
    }

    fun formatKeepImg(html: String?, redirectUrl: URL? = null): String {
        html ?: return ""
        val keepImgHtml = format(html, notImgHtmlRegex)

        //正则的“|”处于顶端而不处于（）中时，具有类似||的熔断效果，故以此机制简化原来的代码
        val matcher = formatImagePattern.matcher(keepImgHtml)
        var appendPos = 0
        val sb = StringBuilder()
        while (matcher.find()) {
            var param = ""
            sb.append(
                keepImgHtml.substring(appendPos, matcher.start()), "<img src=\"${
                    NetworkUtils.getAbsoluteURL(
                        redirectUrl,
                        matcher.group(1)?.let {
                            val urlMatcher = AnalyzeUrl.paramPattern.matcher(it)
                            if (urlMatcher.find()) {
                                param = ',' + it.substring(urlMatcher.end())
                                it.substring(0, urlMatcher.start())
                            } else it
                        } ?: matcher.group(2) ?: matcher.group(3)!!
                    ) + param
                }\">"
            )
            appendPos = matcher.end()
        }
        if (appendPos < keepImgHtml.length) sb.append(
            keepImgHtml.substring(
                appendPos,
                keepImgHtml.length
            )
        )
        return sb.toString()
    }

    /**
     * 统计正文真实可读字数。部分书源的 content 携带
     * `<img src="data:image/png;base64,...">`、内联 `<svg>...</svg>` 等富文本源码，
     * 直接取 content.length 会把整段 Base64/标签算进目录字数（几百字显示成几千字）。
     * 这里先剔除媒体标签及其内容、残留 data: URI 与 Markdown 图片语法，
     * 再按纯文本（解码实体、去空白）计算字符数。
     */
    fun countReadableTextLength(content: String?): Int {
        if (content.isNullOrEmpty()) return 0
        var text = mediaBlockRegex.replace(content, "")
        text = unclosedSvgRegex.replace(text, "")
        text = voidMediaRegex.replace(text, "")
        text = markdownMediaRegex.replace(text, "")
        text = xmlDeclRegex.replace(text, "")
        text = dataUriRegex.replace(text, "")
        // 剩余标签与 HTML 实体交给 Jsoup 按纯文本解出
        text = Jsoup.parse(text).text()
        return text.count { !it.isWhitespace() && it != '\u00a0' && it != '\u3000' }
    }
}

