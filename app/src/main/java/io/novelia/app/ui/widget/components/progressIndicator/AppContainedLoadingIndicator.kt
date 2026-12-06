package io.novelia.app.ui.widget.components.progressIndicator

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.novelia.app.ui.theme.ComposeEngine
import io.novelia.app.ui.theme.LegadoTheme.composeEngine
import io.novelia.app.ui.theme.ThemeResolver
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator as MiuixInfiniteProgressIndicator

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppContainedLoadingIndicator(
    modifier: Modifier = Modifier,
) {
    if (composeEngine == ComposeEngine.Oxygen) {
        io.oxygenx.material3.ProvideMaterial3Content {
            io.oxygenx.ui.feedback.CircularProgressIndicator(modifier = modifier)
        }
        return
    }
    if (ThemeResolver.isMiuixEngine(composeEngine)) {
        MiuixInfiniteProgressIndicator(
            modifier = modifier,
        )
    } else {
        ContainedLoadingIndicator(
            modifier = modifier
        )
    }
}

