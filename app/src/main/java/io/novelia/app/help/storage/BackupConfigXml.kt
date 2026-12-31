// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.help.storage

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File

internal fun readBackupConfigXml(file: File): Map<String, Any?> {
    val xmlText = file.readText()
    require(
        !xmlText.contains("<!DOCTYPE", ignoreCase = true) &&
            !xmlText.contains("<!ENTITY", ignoreCase = true)
    ) {
        "配置 XML 不允许 DOCTYPE 或实体声明"
    }
    val map = mutableMapOf<String, Any?>()
    val factory = XmlPullParserFactory.newInstance()
    runCatching { factory.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false) }
    runCatching { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) }
    runCatching { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    val parser = factory.newPullParser()
    xmlText.reader().use { reader ->
        parser.setInput(reader)
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG) {
                if (parser.depth == 1) {
                    if (parser.name != "map") {
                        skipXmlSubtree(parser)
                    }
                } else {
                    val tagName = parser.name
                    val name = parser.getAttributeValue(null, "name")
                    if (name == null) {
                        skipXmlSubtree(parser)
                    } else {
                        when (tagName) {
                            "string" -> map[name] = parser.nextText()
                            "int" -> {
                                map[name] = parser.getAttributeValue(null, "value")
                                    ?.toInt() ?: error("配置 $name 缺少有效 int 值")
                                skipXmlSubtree(parser)
                            }
                            "long" -> {
                                map[name] = parser.getAttributeValue(null, "value")
                                    ?.toLong() ?: error("配置 $name 缺少有效 long 值")
                                skipXmlSubtree(parser)
                            }
                            "float" -> {
                                map[name] = parser.getAttributeValue(null, "value")
                                    ?.toFloat() ?: error("配置 $name 缺少有效 float 值")
                                skipXmlSubtree(parser)
                            }
                            "boolean" -> {
                                val value = parser.getAttributeValue(null, "value")
                                    ?: error("配置 $name 缺少有效 boolean 值")
                                require(value == "true" || value == "false") {
                                    "配置 $name 的 boolean 值无效"
                                }
                                map[name] = value.toBoolean()
                                skipXmlSubtree(parser)
                            }
                            "set" -> {
                                val items = linkedSetOf<String>()
                                var innerEvent = parser.next()
                                while (!(innerEvent == XmlPullParser.END_TAG && parser.name == "set") &&
                                    innerEvent != XmlPullParser.END_DOCUMENT
                                ) {
                                    if (innerEvent == XmlPullParser.START_TAG) {
                                        if (parser.name == "string") {
                                            items += parser.nextText()
                                        } else {
                                            skipXmlSubtree(parser)
                                        }
                                    }
                                    innerEvent = parser.next()
                                }
                                map[name] = items
                            }
                            else -> skipXmlSubtree(parser)
                        }
                    }
                }
            }
            eventType = parser.next()
        }
    }
    return map
}

private fun skipXmlSubtree(parser: XmlPullParser) {
    var depth = 1
    while (depth > 0) {
        when (parser.next()) {
            XmlPullParser.START_TAG -> depth++
            XmlPullParser.END_TAG -> depth--
            XmlPullParser.END_DOCUMENT -> return
        }
    }
}