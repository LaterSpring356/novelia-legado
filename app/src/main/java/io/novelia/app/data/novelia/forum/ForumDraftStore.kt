package io.novelia.app.data.novelia.forum

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.novelia.app.data.repository.dataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

data class ForumDraft(
    val title: String,
    val body: String,
    val updatedAt: Long,
    /** 分类 slug（新契约）；旧版本存的是 General/Guide/Support，由调用方归一后再用。 */
    val category: String? = null,
)

interface ForumDraftGateway {
    fun observeDraft(targetKey: String): Flow<ForumDraft?>
    suspend fun saveDraft(
        targetKey: String,
        title: String,
        body: String,
        category: String? = null,
    )
    suspend fun clearDraft(targetKey: String)
}

class ForumDraftStore(
    private val context: Context,
) : ForumDraftGateway {
    private val dataStore = context.dataStore

    override fun observeDraft(targetKey: String): Flow<ForumDraft?> {
        return dataStore.data.map { prefs ->
            val title = prefs[draftTitleKey(targetKey)] ?: return@map null
            val body = prefs[draftBodyKey(targetKey)] ?: return@map null
            val updatedAt = prefs[draftUpdatedAtKey(targetKey)] ?: 0L
            ForumDraft(title, body, updatedAt, prefs[draftCategoryKey(targetKey)])
        }
    }

    override suspend fun saveDraft(
        targetKey: String,
        title: String,
        body: String,
        category: String?,
    ) {
        dataStore.edit { prefs ->
            prefs[draftTitleKey(targetKey)] = title
            prefs[draftBodyKey(targetKey)] = body
            prefs[draftUpdatedAtKey(targetKey)] = System.currentTimeMillis()
            if (category.isNullOrBlank()) {
                prefs.remove(draftCategoryKey(targetKey))
            } else {
                prefs[draftCategoryKey(targetKey)] = category
            }
        }
    }

    override suspend fun clearDraft(targetKey: String) {
        dataStore.edit { prefs ->
            prefs.remove(draftTitleKey(targetKey))
            prefs.remove(draftBodyKey(targetKey))
            prefs.remove(draftUpdatedAtKey(targetKey))
            prefs.remove(draftCategoryKey(targetKey))
        }
    }

    private fun draftTitleKey(targetKey: String) = stringPreferencesKey("draft_title_$targetKey")
    private fun draftBodyKey(targetKey: String) = stringPreferencesKey("draft_body_$targetKey")
    private fun draftUpdatedAtKey(targetKey: String) = longPreferencesKey("draft_updated_$targetKey")
    private fun draftCategoryKey(targetKey: String) = stringPreferencesKey("draft_category_$targetKey")
}

class InMemoryForumDraftStore : ForumDraftGateway {
    private val state = MutableStateFlow<Map<String, ForumDraft>>(emptyMap())

    override fun observeDraft(targetKey: String): Flow<ForumDraft?> {
        return state.map { it[targetKey] }
    }

    override suspend fun saveDraft(
        targetKey: String,
        title: String,
        body: String,
        category: String?,
    ) {
        state.update {
            it + (targetKey to ForumDraft(title, body, System.currentTimeMillis(), category))
        }
    }

    override suspend fun clearDraft(targetKey: String) {
        state.update { it - targetKey }
    }
}

