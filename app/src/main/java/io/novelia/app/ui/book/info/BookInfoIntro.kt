package io.novelia.app.ui.book.info

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.text.AppText

@Composable
internal fun BookInfoIntro(intro: String?, isLoading: Boolean) {
    val content = intro?.takeIf { it.isNotBlank() } ?: if (isLoading) null else ""
    AnimatedContent(
        targetState = content,
        modifier = Modifier.fillMaxWidth(),
        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(120)) },
        label = "book-intro",
    ) { text ->
        if (text == null) {
            BookInfoIntroSkeleton()
        } else {
            AppText(
                text = text.ifEmpty { stringResource(R.string.intro_show_null) },
                style = LegadoTheme.typography.bodyMedium,
                color = LegadoTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun BookInfoIntroSkeleton() {
    val loading = stringResource(R.string.loading)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("book-intro-skeleton")
            .semantics {
                contentDescription = loading
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
    ) {
        // Measure six actual text lines so the placeholder follows font size and theme.
        AppText(
            text = "",
            minLines = 6,
            style = LegadoTheme.typography.bodyMedium,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Column(
            modifier = Modifier.matchParentSize(),
            verticalArrangement = Arrangement.SpaceAround,
        ) {
            listOf(1f, 1f, 1f, 0.92f, 0.78f, 0.55f).forEach { fraction ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(LegadoTheme.colorScheme.surfaceContainerHigh),
                )
            }
        }
    }
}
