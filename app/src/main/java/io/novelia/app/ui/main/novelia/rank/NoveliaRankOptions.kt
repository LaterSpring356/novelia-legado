// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main.novelia.rank

import androidx.annotation.StringRes
import io.novelia.app.R

data class NoveliaRankDescriptor(
    val providerId: String,
    val typeId: String,
    @param:StringRes val titleRes: Int,
    val genreOptions: List<String> = emptyList(),
    val rangeOptions: List<String>,
    val statusOptions: List<String>,
    val tracksPage: Boolean,
)

val NOVELIA_RANK_DESCRIPTORS = listOf(
    NoveliaRankDescriptor(
        providerId = "syosetu",
        typeId = "1",
        titleRes = R.string.novelia_rank_syosetu_genre,
        genreOptions = listOf(
            "恋爱：异世界",
            "恋爱：现实世界",
            "幻想：高幻想",
            "幻想：低幻想",
            "文学：纯文学",
            "文学：人性剧",
            "文学：历史",
            "文学：推理",
            "文学：恐怖",
            "文学：动作",
            "文学：喜剧",
            "科幻：VR游戏",
            "科幻：宇宙",
            "科幻：空想科学",
            "科幻：惊悚",
            "其他：童话",
            "其他：诗",
            "其他：散文",
            "其他：其他",
        ),
        rangeOptions = listOf("总计", "每年", "季度", "每月", "每周", "每日"),
        statusOptions = listOf("全部", "短篇", "连载", "完结"),
        tracksPage = true,
    ),
    NoveliaRankDescriptor(
        providerId = "syosetu",
        typeId = "2",
        titleRes = R.string.novelia_rank_syosetu_overall,
        rangeOptions = listOf("总计", "每年", "季度", "每月", "每周", "每日"),
        statusOptions = listOf("全部", "短篇", "连载", "完结"),
        tracksPage = true,
    ),
    NoveliaRankDescriptor(
        providerId = "syosetu",
        typeId = "3",
        titleRes = R.string.novelia_rank_syosetu_isekai,
        genreOptions = listOf("恋爱", "幻想", "文学/科幻/其他"),
        rangeOptions = listOf("总计", "每年", "季度", "每月", "每周", "每日"),
        statusOptions = listOf("全部", "短篇", "连载", "完结"),
        tracksPage = true,
    ),
    NoveliaRankDescriptor(
        providerId = "kakuyomu",
        typeId = "1",
        titleRes = R.string.novelia_rank_kakuyomu_genre,
        genreOptions = listOf(
            "综合",
            "异世界幻想",
            "现代幻想",
            "科幻",
            "恋爱",
            "浪漫喜剧",
            "现代戏剧",
            "恐怖",
            "推理",
            "散文·纪实",
            "历史·时代·传奇",
            "创作论·评论",
            "诗·童话·其他",
        ),
        rangeOptions = listOf("总计", "每年", "每月", "每周", "每日"),
        statusOptions = listOf("全部", "长篇", "短篇"),
        tracksPage = false,
    ),
)

fun noveliaRankDescriptor(providerId: String, typeId: String): NoveliaRankDescriptor? =
    NOVELIA_RANK_DESCRIPTORS.firstOrNull {
        it.providerId == providerId && it.typeId == typeId
    }
