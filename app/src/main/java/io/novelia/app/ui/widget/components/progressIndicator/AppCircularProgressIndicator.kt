package io.novelia.app.ui.widget.components.progressIndicator

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme.composeEngine
import io.novelia.app.ui.theme.ThemeResolver
import androidx.compose.material3.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator as MiuixCircularProgressIndicator

@Composable
fun AppCircularProgressIndicator(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    strokeWidth: Dp = if (composeEngine == ComposeEngine.Oxygen) {
        io.oxygenx.ui.feedback.ProgressDefaults.CircularStroke
    } else {
        4.dp
    },
) {
    if (composeEngine == ComposeEngine.Oxygen) {
        io.oxygenx.material3.ProvideMaterial3Content {
            io.oxygenx.ui.feedback.CircularProgressIndicator(
                modifier = modifier,
                progress = progress,
                strokeWidth = strokeWidth,
            )
        }
        return
    }
    if (ThemeResolver.isMiuixEngine(composeEngine)) {
        MiuixCircularProgressIndicator(
            modifier = modifier,
            progress = progress,
            strokeWidth = strokeWidth,
        )
    } else {
        if (progress != null) {
            CircularProgressIndicator(
                progress = { progress },
                modifier = modifier,
                strokeWidth = strokeWidth,
            )
        } else {
            CircularProgressIndicator(
                modifier = modifier
            )
        }
    }
}

