package io.novelia.app.ui.book.info

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.utils.splitNotBlank

/** Split multi-value author / artist / publisher fields into independent labels. */
fun splitMetaLabels(raw: String): List<String> =
    raw.splitNotBlank(",", "、", "/", "／").distinct().toList()

/**
 * One plain text line: `作者：甲 / 乙`, each name independently clickable (no chip chrome).
 */
@Composable
fun InlineMetaNameRow(
    prefix: String,
    values: List<String>,
    modifier: Modifier = Modifier,
    prefixStyle: TextStyle = LegadoTheme.typography.bodyLarge,
    onValueClick: ((String) -> Unit)? = null,
) {
    if (values.isEmpty()) return
    val color = LegadoTheme.colorScheme.onSurfaceVariant
    val annotated = remember(prefix, values, color, onValueClick) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = color)) {
                append(prefix)
            }
            values.forEachIndexed { index, value ->
                if (index > 0) {
                    withStyle(SpanStyle(color = color)) {
                        append(" / ")
                    }
                }
                if (onValueClick != null) {
                    withLink(
                        LinkAnnotation.Clickable(
                            tag = "meta-$index-$value",
                            styles = TextLinkStyles(style = SpanStyle(color = color)),
                            linkInteractionListener = { onValueClick(value) },
                        ),
                    ) {
                        append(value)
                    }
                } else {
                    withStyle(SpanStyle(color = color)) {
                        append(value)
                    }
                }
            }
        }
    }
    val baseStyle = prefixStyle.merge(color = color)
    BasicText(
        text = annotated,
        modifier = modifier,
        style = baseStyle,
        overflow = TextOverflow.Ellipsis,
        maxLines = 2,
    )
}
