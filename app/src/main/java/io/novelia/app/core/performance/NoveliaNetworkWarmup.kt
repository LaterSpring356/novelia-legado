// SPDX-License-Identifier: GPL-3.0-only
package io.novelia.app.core.performance

import io.novelia.app.domain.novelia.NoveliaContentKind
import io.novelia.app.domain.novelia.NoveliaDiscoverRepository
import io.novelia.app.domain.novelia.NoveliaSearchFilters
import io.novelia.app.ui.main.MainUiJankProbe
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope

class NoveliaNetworkWarmup(
    private val repository: NoveliaDiscoverRepository,
    private val bannerEnabled: () -> Boolean = { true },
) {
    suspend fun warm(includeWenku: Boolean) {
        MainUiJankProbe.event("network.warm.start includeWenku=$includeWenku")
        supervisorScope {
            if (bannerEnabled()) launch { runCatching { repository.listBanners() } }
            launch {
                runCatching {
                    repository.list(
                        kind = NoveliaContentKind.Web,
                        page = 0,
                        pageSize = 20,
                        query = "",
                        filters = NoveliaSearchFilters.DEFAULT,
                    )
                }
            }
            if (includeWenku) {
                launch {
                    runCatching {
                        repository.list(
                            kind = NoveliaContentKind.Wenku,
                            page = 0,
                            pageSize = 24,
                            query = "",
                            filters = NoveliaSearchFilters.DEFAULT,
                        )
                    }
                }
            }
        }
        MainUiJankProbe.event("network.warm.done")
    }
}
