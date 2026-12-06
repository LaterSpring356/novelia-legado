package io.novelia.app.ui.main.novelia.forum

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * 编辑器内联错误。
 *
 * 静态校验文案只带资源 id —— 纯 JVM 单测里 splitties `appCtx` 未初始化，
 * 解析必须留在 Composable；服务端/动态文案（如「账号受限」）则原样透传，两者都不能丢。
 */
sealed interface ForumReplyError {
    data class Res(@StringRes val res: Int) : ForumReplyError
    data class Text(val text: String) : ForumReplyError
}

@Composable
fun ForumReplyError.asText(): String = when (this) {
    is ForumReplyError.Res -> stringResource(res)
    is ForumReplyError.Text -> text
}
