package io.novelia.app.ui.main

import android.content.Context
import android.content.Intent
import io.novelia.app.ui.main.novelia.discover.DiscoverSection

object MainIntent {
    const val EXTRA_START_ROUTE = "startRoute"
    const val EXTRA_CACHE_GROUP_ID = "extra_cache_group_id"
    const val EXTRA_CACHE_KIND = "extra_cache_kind"
    const val EXTRA_SEARCH_KEY = "extra_search_key"
    const val EXTRA_SEARCH_SCOPE = "extra_search_scope"
    const val EXTRA_SEARCH_SECTION = "extra_search_section"
    const val EXTRA_BOOK_NAME = "name"
    const val EXTRA_BOOK_AUTHOR = "author"
    const val EXTRA_BOOK_URL = "bookUrl"
    const val EXTRA_BOOK_ORIGIN = "origin"
    const val EXTRA_BOOK_COVER = "coverPath"
    const val EXTRA_READ_ALOUD = "readAloud"
    const val EXTRA_SHOW_READ_ALOUD_CONTROLS = "showReadAloudControls"
    const val EXTRA_IN_BOOKSHELF = "inBookshelf"
    const val EXTRA_CHAPTER_CHANGED = "chapterChanged"

    /** 悬浮窗胶囊请求打开听书播放浮层（上游 db8e715d8a；阶段 4 接线后生效）。 */
    const val EXTRA_OPEN_READ_ALOUD_PLAYER = "open_read_aloud_player"
    const val EXTRA_OPEN_AUDIO_PLAYER = "open_audio_player"
    const val EXTRA_FORUM_ARTICLE_ID = "forumArticleId"
    const val EXTRA_RETURN_TARGET = "returnTarget"

    fun createLauncherIntent(context: Context): Intent {
        val launcherComponent =
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.component
        return if (launcherComponent != null) {
            Intent().setComponent(launcherComponent)
        } else {
            Intent(context, MainActivity::class.java)
        }
    }

    fun createHomeIntent(context: Context): Intent {
        return createLauncherIntent(context).apply {
            putExtra(EXTRA_START_ROUTE, MainRouteConst.ROUTE_MAIN)
        }
    }

    /** Presentation only: no reader route and no implicit play/resume flag. */
    fun createReadAloudPlayerIntent(context: Context): Intent = createLauncherIntent(context).apply {
        putExtra(EXTRA_OPEN_READ_ALOUD_PLAYER, true)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    /** 有声书与朗读共用同窗口 morph 浮层；Activity 仅保留兼容旧深链。 */
    fun createAudioPlayIntent(
        context: Context,
        bookUrl: String,
        inBookshelf: Boolean = true,
    ): Intent = createLauncherIntent(context).apply {
        putExtra(EXTRA_OPEN_AUDIO_PLAYER, true)
        putExtra(EXTRA_BOOK_URL, bookUrl)
        putExtra(EXTRA_IN_BOOKSHELF, inBookshelf)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    fun createBookshelfManageScreenIntent(
        context: Context,
        groupId: Long = -1L,
        kindOrdinal: Int = -1,
    ): Intent {
        return createLauncherIntent(context).apply {
            putExtra(EXTRA_START_ROUTE, MainRouteConst.ROUTE_CACHE)
            putExtra(EXTRA_CACHE_GROUP_ID, groupId)
            putExtra(EXTRA_CACHE_KIND, kindOrdinal)
        }
    }

    fun createCacheIntent(
        context: Context,
        groupId: Long = -1L,
        kindOrdinal: Int = -1,
    ): Intent = createBookshelfManageScreenIntent(context, groupId, kindOrdinal)

    fun createReadBookIntent(
        context: Context,
        bookUrl: String? = null,
        readAloud: Boolean = false,
        inBookshelf: Boolean = true,
        chapterChanged: Boolean = false,
        showReadAloudControls: Boolean = false,
    ): Intent {
        return createLauncherIntent(context).apply {
            putExtra(EXTRA_START_ROUTE, MainRouteConst.ROUTE_READ_BOOK)
            bookUrl?.let { putExtra(EXTRA_BOOK_URL, it) }
            putExtra(EXTRA_READ_ALOUD, readAloud)
            putExtra(EXTRA_SHOW_READ_ALOUD_CONTROLS, showReadAloudControls)
            putExtra(EXTRA_IN_BOOKSHELF, inBookshelf)
            putExtra(EXTRA_CHAPTER_CHANGED, chapterChanged)
        }
    }

    fun createSourceLoginIntent(
        context: Context,
        sourceKey: String,
        bookUrl: String? = null,
        bookType: Int = 0,
    ): Intent {
        return createLauncherIntent(context).apply {
            putExtra(EXTRA_START_ROUTE, MainRouteConst.ROUTE_SOURCE_LOGIN)
            putExtra("type", "httpTts")
            putExtra("key", sourceKey)
            bookUrl?.let { putExtra(EXTRA_BOOK_URL, it) }
            putExtra("bookType", bookType)
        }
    }

    fun createSearchIntent(
        context: Context,
        key: String? = null,
        scopeRaw: String? = null,
        section: DiscoverSection? = null,
    ): Intent {
        return createLauncherIntent(context).apply {
            putExtra(EXTRA_START_ROUTE, MainRouteConst.ROUTE_SEARCH)
            putExtra(EXTRA_SEARCH_KEY, key)
            section?.let { putExtra(EXTRA_SEARCH_SECTION, it.name) }
            scopeRaw?.takeIf { it.isNotBlank() }?.let {
                putExtra(EXTRA_SEARCH_SCOPE, it)
            }
        }
    }

    fun createBookInfoIntent(
        context: Context,
        name: String? = null,
        author: String? = null,
        bookUrl: String,
        origin: String? = null,
        coverPath: String? = null
    ): Intent {
        return createLauncherIntent(context).apply {
            putExtra(EXTRA_START_ROUTE, MainRouteConst.ROUTE_BOOK_INFO)
            putExtra(EXTRA_BOOK_NAME, name)
            putExtra(EXTRA_BOOK_AUTHOR, author)
            putExtra(EXTRA_BOOK_URL, bookUrl)
            putExtra(EXTRA_BOOK_ORIGIN, origin)
            putExtra(EXTRA_BOOK_COVER, coverPath)
        }
    }

    fun createForumArticleIntent(context: Context, articleId: String): Intent =
        createLauncherIntent(context).apply {
            putExtra(EXTRA_START_ROUTE, MainRouteConst.ROUTE_FORUM_ARTICLE)
            putExtra(EXTRA_FORUM_ARTICLE_ID, articleId)
        }

    fun createNoveliaAuthIntent(context: Context, returnTarget: String? = null): Intent =
        createLauncherIntent(context).apply {
            putExtra(EXTRA_START_ROUTE, MainRouteConst.ROUTE_NOVELIA_AUTH)
            returnTarget?.takeIf { it.isNotBlank() }?.let {
                putExtra(EXTRA_RETURN_TARGET, it)
            }
        }
}

