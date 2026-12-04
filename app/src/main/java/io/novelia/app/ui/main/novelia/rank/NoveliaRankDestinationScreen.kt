// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.ui.main.novelia.rank

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.novelia.app.domain.novelia.NoveliaBookSummary
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** Main-navigation entry for rankings, kept separate from Discovery. */
@Composable
fun NoveliaRankDestinationScreen(
    isActive: Boolean,
    onOpenBookInfo: (NoveliaBookSummary) -> Unit,
) {
    val defaultDescriptor = NOVELIA_RANK_DESCRIPTORS.first()
    var providerId by rememberSaveable { mutableStateOf(defaultDescriptor.providerId) }
    var typeId by rememberSaveable { mutableStateOf(defaultDescriptor.typeId) }
    val descriptor = NOVELIA_RANK_DESCRIPTORS.firstOrNull {
        it.providerId == providerId && it.typeId == typeId
    } ?: defaultDescriptor
    val viewModel = koinViewModel<NoveliaRankViewModel>(
        key = "MainNoveliaRank:${descriptor.providerId}:${descriptor.typeId}",
        parameters = { parametersOf(descriptor.providerId, descriptor.typeId) },
    )

    LaunchedEffect(isActive, viewModel) {
        if (isActive && viewModel.uiState.value.page < 0) {
            viewModel.onIntent(NoveliaRankIntent.LoadInitial)
        }
    }

    key(descriptor.providerId, descriptor.typeId) {
        NoveliaRankScreen(
            viewModel = viewModel,
            onBack = {},
            onOpenBookInfo = onOpenBookInfo,
            showBackButton = false,
            onSelectRank = { selected ->
                providerId = selected.providerId
                typeId = selected.typeId
            },
        )
    }
}
