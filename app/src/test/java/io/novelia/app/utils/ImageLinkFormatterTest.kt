package io.novelia.app.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageLinkFormatterTest {

    @Test
    fun `bare image url becomes img tag`() {
        assertEquals(
            "看图 <img src=\"https://a.com/1.jpg\"> 结束",
            ImageLinkFormatter.format("看图 https://a.com/1.jpg 结束")
        )
    }

    @Test
    fun `bare image url keeps query string`() {
        assertEquals(
            "<img src=\"https://a.com/1.jpg?w=100&h=2\">",
            ImageLinkFormatter.format("https://a.com/1.jpg?w=100&h=2")
        )
    }

    @Test
    fun `protocol relative url becomes img tag`() {
        assertEquals(
            "<img src=\"//cdn.a.com/1.webp\">",
            ImageLinkFormatter.format("//cdn.a.com/1.webp")
        )
    }

    @Test
    fun `common and modern image extensions become img tags`() {
        listOf(
            "apng", "avif", "bmp", "cur", "dib", "gif", "heic", "heif", "ico",
            "jfif", "jpe", "jpeg", "jpg", "jxl", "pjpeg", "pjp", "png", "svg", "svgz",
            "tif", "tiff", "webp"
        ).forEach { ext ->
            assertEquals(
                "<img src=\"https://a.com/1.$ext\">",
                ImageLinkFormatter.format("https://a.com/1.$ext")
            )
        }
    }

    @Test
    fun `image format query parameter becomes img tag`() {
        listOf(
            "format=webp", "fm=avif", "type=heic", "ext=jxl", "mime=image/png"
        ).forEach { query ->
            val src = "https://a.com/image?$query"
            assertEquals("<img src=\"$src\">", ImageLinkFormatter.format(src))
        }
    }

    @Test
    fun `non image page url is untouched`() {
        val text = "访问 https://a.com/a.png.html 和 https://a.com/page?format=html 看看"
        assertEquals(text, ImageLinkFormatter.format(text))
    }

    @Test
    fun `markdown image becomes img tag`() {
        assertEquals(
            "前文 <img src=\"https://a.com/1.jpg\"> 后文",
            ImageLinkFormatter.format("前文 ![说明](https://a.com/1.jpg) 后文")
        )
    }

    @Test
    fun `bbcode image becomes img tag`() {
        assertEquals(
            "<img src=\"https://a.com/1.jpg\">",
            ImageLinkFormatter.format("[IMG]https://a.com/1.jpg[/img]")
        )
    }

    @Test
    fun `labeled extensionless image link becomes img tag`() {
        val src = "https://52550.mitemin.net/userpageimage/viewimagebig/icode/i124000"
        assertEquals(
            "插图 <img src=\"$src\">",
            ImageLinkFormatter.format("插图 <图片>$src")
        )
    }

    @Test
    fun `inline base64 data uri becomes img tag`() {
        val src = "data:image/png;base64,iVBORw0KGgo="
        assertEquals("<img src=\"$src\">", ImageLinkFormatter.format(src))
    }

    @Test
    fun `anchor pointing at image becomes img tag`() {
        assertEquals(
            "<img src=\"https://a.com/1.jpg\">",
            ImageLinkFormatter.format("<a href=\"https://a.com/1.jpg\">点此查看</a>")
        )
    }

    @Test
    fun `anchor pointing at web page is untouched`() {
        val text = "<a href=\"https://a.com/page\">点击查看</a>"
        assertEquals(text, ImageLinkFormatter.format(text))
    }

    @Test
    fun `existing img tag is not wrapped again`() {
        val text = "<img src=\"https://a.com/1.jpg\">"
        assertEquals(text, ImageLinkFormatter.format(text))
    }

    @Test
    fun `usehtml block is left alone`() {
        val text = "<usehtml><img src=\"https://a.com/1.jpg\"></usehtml>"
        assertEquals(text, ImageLinkFormatter.format(text))
    }

    @Test
    fun `relative markdown url is resolved against chapter url`() {
        assertEquals(
            "<img src=\"https://a.com/img/1.jpg\">",
            ImageLinkFormatter.format("![](/img/1.jpg)", "https://a.com/book/1.html")
        )
    }

    @Test
    fun `local book chapter url does not mangle absolute url`() {
        assertEquals(
            "<img src=\"https://a.com/1.jpg\">",
            ImageLinkFormatter.format("https://a.com/1.jpg", "1a2b3c4d5e6f7890")
        )
    }

    @Test
    fun `text without image link is untouched`() {
        val text = "　　这是一段普通的正文，没有任何图片。"
        assertEquals(text, ImageLinkFormatter.format(text))
    }
}
