package io.novelia.app.ui.main.bookshelf

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.novelia.app.R
import io.novelia.app.ui.widget.components.alert.AppAlertDialog

@Composable
fun RemoveFavoriteConfirmDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AppAlertDialog(
        show = show,
        onDismissRequest = onDismiss,
        title = stringResource(R.string.bookshelf_remove_favorite),
        text = stringResource(R.string.bookshelf_remove_favorite_desc),
        confirmText = stringResource(R.string.confirm),
        onConfirm = onConfirm,
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = onDismiss,
    )
}