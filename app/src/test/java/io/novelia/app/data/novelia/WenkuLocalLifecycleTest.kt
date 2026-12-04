package io.novelia.app.data.novelia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WenkuLocalLifecycleTest {

    @Test
    fun `favorited parent and its volumes are preserved`() {
        val parentUrl = wenkuUrl("saved")
        val plan = WenkuLocalLifecycle.planUnfavoritedWenkuWipe(
            listOf(
                parent(parentUrl, "saved", isNotShelf = false),
                volume(parentUrl, "saved"),
            )
        )

        assertTrue(plan.parentBookUrls.isEmpty())
        assertTrue(plan.novelIds.isEmpty())
    }

    @Test
    fun `unfavorited parent and orphan volume are selected`() {
        val lostParentUrl = wenkuUrl("lost")
        val savedParentUrl = wenkuUrl("saved")
        val plan = WenkuLocalLifecycle.planUnfavoritedWenkuWipe(
            listOf(
                parent(lostParentUrl, "lost", isNotShelf = true),
                parent(savedParentUrl, "saved", isNotShelf = false),
                volume(savedParentUrl, "saved"),
                volume(parentUrl = null, novelId = "orphan"),
            )
        )

        assertEquals(listOf(lostParentUrl), plan.parentBookUrls)
        assertEquals(setOf("lost", "orphan"), plan.novelIds.toSet())
    }

    private fun parent(
        bookUrl: String,
        novelId: String,
        isNotShelf: Boolean,
    ) = WenkuLocalLifecycle.BookRef(
        bookUrl = bookUrl,
        origin = NoveliaBookMirror.ORIGIN_WENKU,
        isNotShelf = isNotShelf,
        novelId = novelId,
    )

    private fun volume(
        parentUrl: String?,
        novelId: String,
    ) = WenkuLocalLifecycle.BookRef(
        bookUrl = "volume:$novelId",
        origin = NoveliaBookMirror.ORIGIN_WENKU_VOLUME,
        isNotShelf = true,
        novelId = novelId,
        parentBookUrl = parentUrl,
    )

    private fun wenkuUrl(novelId: String): String =
        "https://n.novelia.cc/api/wenku/$novelId"
}
