package io.novelia.app.data.novelia

import io.novelia.app.domain.novelia.NoveliaContentRepository
import io.novelia.app.domain.novelia.NoveliaForumRepository
import io.novelia.app.domain.novelia.NoveliaLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.withLock

class NoveliaLinkMetadataResolver(
    private val forumRepository: NoveliaForumRepository,
    private val contentRepository: NoveliaContentRepository,
) {
    private val cache = LinkedHashMap<String, String>(64, 0.75f, true)
    private val inFlight = mutableMapOf<String, Deferred<String?>>()
    private val mutex = Mutex()
    private val requests = Semaphore(4)

    suspend fun title(link: NoveliaLink): String? = coroutineScope {
        val key = link.canonicalUrl
        val cached = mutex.withLock { cache[key] }
        if (cached != null) return@coroutineScope cached
        val deferred = mutex.withLock {
            inFlight[key] ?: async(Dispatchers.IO) {
                requests.withPermit { loadTitle(link) }
            }.also { inFlight[key] = it }
        }
        val result = try {
            deferred.await()
        } finally {
            withContext(NonCancellable) {
                mutex.withLock {
                    if (inFlight[key] === deferred) inFlight.remove(key)
                }
            }
        }
        mutex.withLock {
            if (!result.isNullOrBlank()) {
                cache[key] = result
                while (cache.size > 64) cache.remove(cache.entries.first().key)
            }
        }
        result
    }

    private suspend fun loadTitle(link: NoveliaLink): String? = try {
        when (link) {
            is NoveliaLink.Forum ->
                forumRepository.getArticle(link.articleId, page = 0, force = false).article.title
            is NoveliaLink.ForumCategory -> null
            is NoveliaLink.WebNovel ->
                contentRepository.getWebNovelDetail(link.providerId, link.novelId).displayTitle
            is NoveliaLink.Wenku -> contentRepository.getWenkuDetail(link.novelId).displayTitle
        }
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        null
    }
}
