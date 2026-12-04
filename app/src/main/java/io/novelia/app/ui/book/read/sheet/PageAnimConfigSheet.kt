package io.novelia.app.ui.book.read.sheet

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.novelia.app.R
import io.novelia.app.constant.PageAnim
import io.novelia.app.help.config.ReadBookConfig
import io.novelia.app.model.ReadBook
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.settingItem.TinyDropdownSettingItem

private val speedEntries = listOf(
    R.string.page_turn_speed_fastest,
    R.string.page_turn_speed_fast,
    R.string.page_turn_speed_moderate,
    R.string.page_turn_speed_elegant,
)

internal data class PageAnimOption(val value: Int, val labelRes: Int)

internal val pageAnimOptions = listOf(
    PageAnimOption(PageAnim.coverPageAnim, R.string.page_anim_cover),
    PageAnimOption(PageAnim.slidePageAnim, R.string.page_anim_slide),
    PageAnimOption(PageAnim.simulationPageAnim, R.string.page_anim_simulation),
    PageAnimOption(PageAnim.scrollPageAnim, R.string.page_anim_scroll),
    PageAnimOption(PageAnim.fadePageAnim, R.string.page_anim_fade),
    PageAnimOption(PageAnim.noAnim, R.string.page_anim_none),
    PageAnimOption(PageAnim.parallaxPageAnim, R.string.page_anim_parallax),
)

internal val perBookPageAnimOptions = listOf(
    PageAnimOption(-1, R.string.btn_default_s),
) + pageAnimOptions

@Composable
fun PageAnimConfigSheet(
    onDismissRequest: () -> Unit,
    onAnimChanged: () -> Unit,
    pageAnimSpeed: Int,
    onPageAnimSpeedChanged: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        containerColor = LegadoTheme.colorScheme.surfaceContainer,
        title = { Text(stringResource(R.string.page_anim)) },
        text = {
            Column {
                TinyDropdownSettingItem(
                    title = stringResource(R.string.page_anim),
                    selectedValue = ReadBook.book?.getPageAnim()?.toString() ?: "-1",
                    displayEntries = perBookPageAnimOptions
                        .map { stringResource(it.labelRes) }
                        .toTypedArray(),
                    entryValues = perBookPageAnimOptions
                        .map { it.value.toString() }
                        .toTypedArray(),
                    onValueChange = {
                        ReadBook.book?.setPageAnim(it.toInt())
                        onAnimChanged()
                        onDismissRequest()
                    },
                )
                // 翻页速度挡位（上游 58b0e2cdbf）：只改折算基准时长，覆盖/滑动/渐变/
                // 仿真/滚动全动画统一变速；落盘 ordinal，改挡即时生效。
                TinyDropdownSettingItem(
                    title = stringResource(R.string.page_turn_speed),
                    selectedValue = pageAnimSpeed.toString(),
                    displayEntries = speedEntries.map { stringResource(it) }.toTypedArray(),
                    entryValues = speedEntries.indices.map { it.toString() }.toTypedArray(),
                    onValueChange = {
                        onPageAnimSpeedChanged(it.toInt())
                    },
                )
            }
        },
        confirmButton = {},
    )
}

