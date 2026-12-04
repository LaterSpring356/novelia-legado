package io.novelia.app.ui.main

import androidx.compose.runtime.Stable
import androidx.navigation3.runtime.NavKey
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** One-shot results returned from a book-page route to its parent route. */
sealed interface BookPageResult {
    @Stable
    data class ChapterSelected(
        val index: Int,
        val position: Int = 0,
    ) : BookPageResult

    data object TocCancelled : BookPageResult

    data object InfoEdited : BookPageResult

    data object RulesChanged : BookPageResult

    data class BookInfoClosed(val resultCode: Int?) : BookPageResult

    @Stable
    data class TxtTocRuleChosen(val rule: String) : BookPageResult
}

/**
 * Process-local navigation state shared by MainActivity and nested route hosts.
 *
 * The back stack is retained as a StateFlow so overlay hosts can observe the current route.
 * Book-page results are keyed by their parent route and survive while that route remains in
 * the stack, including when a retained reader entry is temporarily covered by another page.
 */
class MainNavRouteTracker {

    private val _backStack = MutableStateFlow<List<NavKey>>(emptyList())
    val backStack: StateFlow<List<NavKey>> = _backStack.asStateFlow()

    val currentRoute: NavKey?
        get() = _backStack.value.lastOrNull()

    private val _bookPageResults =
        MutableStateFlow<PersistentMap<NavKey, BookPageResult>>(persistentMapOf())
    val bookPageResults: StateFlow<PersistentMap<NavKey, BookPageResult>> =
        _bookPageResults.asStateFlow()

    fun reportBookPageResult(parent: NavKey, result: BookPageResult) {
        _bookPageResults.update { it.put(parent, result) }
    }

    fun takeBookPageResult(parent: NavKey): BookPageResult? {
        val result = _bookPageResults.value[parent] ?: return null
        _bookPageResults.update { it.remove(parent) }
        return result
    }

    fun onBackStackChanged(backStack: List<NavKey>) {
        _backStack.value = backStack.toList()

        val activeRoutes = backStack.toSet()
        val pageResults = _bookPageResults.value
        var updatedResults = pageResults
        pageResults.keys
            .filterNot { it in activeRoutes }
            .forEach { updatedResults = updatedResults.remove(it) }
        if (updatedResults !== pageResults) {
            _bookPageResults.value = updatedResults
        }
    }
}
