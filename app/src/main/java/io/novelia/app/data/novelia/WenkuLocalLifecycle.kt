package io.novelia.app.data.novelia

import io.novelia.app.data.appDb
import io.novelia.app.help.book.BookHelp

/**
 * 文库本地仓生命周期纯决策：
 * 1. 取消收藏/合并删除时是否级联清卷仓
 * 2. 「未收藏文库」一键清目标选择
 * 3. merge 删除列表是否包含 notShelf 残留
 */
object WenkuLocalLifecycle {

  /** 删除/取消收藏父书时，若需级联清卷仓则返回 novelId */
  fun cascadeNovelIdOnParentRemove(origin: String, bookUrl: String): String? =
    if (origin == NoveliaBookMirror.ORIGIN_WENKU) NoveliaBookMirror.parseWenkuBookUrl(bookUrl) else null

  data class BookRef(
    val bookUrl: String,
    val origin: String,
    val isNotShelf: Boolean,
    val novelId: String? = null,
    val parentBookUrl: String? = null,
  )

  data class UnfavoritedWipePlan(
    val parentBookUrls: List<String>,
    val novelIds: List<String>,
  )

  /**
   * 选择「未收藏文库」一键清目标：
   * - notShelf 的 wenku 父书
   * - 其卷 + 孤儿卷（不属于已收藏 novelId 或 favorited parent）
   * 已收藏（非 notShelf）父书及其卷保留。
   */
  fun planUnfavoritedWenkuWipe(books: List<BookRef>): UnfavoritedWipePlan {
    val favoritedNovelIds = books
      .filter { it.origin == NoveliaBookMirror.ORIGIN_WENKU && !it.isNotShelf }
      .mapNotNull { it.novelId ?: NoveliaBookMirror.parseWenkuBookUrl(it.bookUrl) }
      .toSet()

    val favoritedParentUrls = books
      .filter { it.origin == NoveliaBookMirror.ORIGIN_WENKU && !it.isNotShelf }
      .map { it.bookUrl }
      .toSet()

    val unfavoritedParents = books.filter { it.origin == NoveliaBookMirror.ORIGIN_WENKU && it.isNotShelf }
    val parentUrls = unfavoritedParents.map { it.bookUrl }
    val novelIds = linkedSetOf<String>()

    unfavoritedParents.forEach { p ->
      (p.novelId ?: NoveliaBookMirror.parseWenkuBookUrl(p.bookUrl))?.let { novelIds += it }
    }

    books.filter { it.origin == NoveliaBookMirror.ORIGIN_WENKU_VOLUME }.forEach { vol ->
      val nid = vol.novelId ?: return@forEach
      if (nid in favoritedNovelIds) return@forEach
      val parentUrl = vol.parentBookUrl
      if (parentUrl != null && parentUrl in favoritedParentUrls) return@forEach
      novelIds += nid
    }

    return UnfavoritedWipePlan(parentUrls, novelIds.toList())
  }

  /** merge 删除列表：notShelf 残留不参与云同步删除 */
  fun isShelfMirrorEligibleForRemoteDelete(isNotShelf: Boolean): Boolean = !isNotShelf
}
