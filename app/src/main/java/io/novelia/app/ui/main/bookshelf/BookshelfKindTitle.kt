package io.novelia.app.ui.main.bookshelf

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.novelia.app.R
import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.ui.theme.LegadoTheme
import io.novelia.app.ui.widget.components.text.AdaptiveAnimatedText

@Composable
internal fun BookshelfKindTitle(
    kind: NoveliaContentKind,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val isWeb = kind == NoveliaContentKind.Web
    val webLabel = stringResource(R.string.novelia_kind_web)
    val wenkuLabel = stringResource(R.string.novelia_kind_wenku)
    val switchDesc = stringResource(R.string.novelia_switch_kind)
    val currentLabel = if (isWeb) webLabel else wenkuLabel
    val titleColor = LocalTextStyle.current.color.takeOrElse { LegadoTheme.colorScheme.onSurface }
    val mutedColor = titleColor.copy(alpha = 0.38f)

    val webColor by animateColorAsState(
        targetValue = if (isWeb) titleColor else mutedColor,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "kindWebColor",
    )
    val wenkuColor by animateColorAsState(
        targetValue = if (isWeb) mutedColor else titleColor,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "kindWenkuColor",
    )

    Row(
        modifier = modifier
            .semantics {
                contentDescription = "$switchDesc，$currentLabel"
                role = Role.Button
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onToggle)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AdaptiveAnimatedText(
            text = webLabel,
            useCharMode = false,
            color = webColor,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
        AdaptiveAnimatedText(
            text = " / ",
            useCharMode = false,
            color = mutedColor,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
        AdaptiveAnimatedText(
            text = wenkuLabel,
            useCharMode = false,
            color = wenkuColor,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }
}
