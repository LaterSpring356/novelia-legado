package io.novelia.app.ui.book.group

import android.app.Application
import io.novelia.app.base.BaseViewModel
import io.novelia.app.data.entities.BookGroup
import io.novelia.app.data.entities.TagGroupRule
import io.novelia.app.data.repository.BookGroupRepository
import io.novelia.app.data.repository.TagGroupRuleRepository
import io.novelia.app.domain.usecase.RemoveBookGroupAssignmentUseCase

class GroupViewModel(
    application: Application,
    private val bookGroupRepository: BookGroupRepository,
    private val removeBookGroupAssignmentUseCase: RemoveBookGroupAssignmentUseCase
) : BaseViewModel(application) {

    private val tagGroupRuleRepository = TagGroupRuleRepository()

    fun upGroup(vararg bookGroup: BookGroup, finally: (() -> Unit)? = null) {
        execute {
            bookGroupRepository.update(*bookGroup)
        }.onFinally {
            finally?.invoke()
        }
    }

    /**
     * 更新分组 + 绑定/解绑标签规则，同一 [execute] 内完成，避免两路异步交错。
     */
    fun saveGroupWithTagRule(
        group: BookGroup,
        patternEnabled: Boolean,
        pattern: String?,
        existingRule: TagGroupRule?,
        finally: (() -> Unit)? = null,
    ) {
        execute {
            bookGroupRepository.update(group)
            when {
                patternEnabled && !pattern.isNullOrBlank() -> {
                    val rule = (existingRule ?: TagGroupRule(groupName = group.groupName, pattern = pattern))
                        .copy(groupName = group.groupName, pattern = pattern)
                    val existing = tagGroupRuleRepository.getByGroupName(rule.groupName)
                    if (existing != null) {
                        tagGroupRuleRepository.update(rule.copy(id = existing.id))
                    } else {
                        tagGroupRuleRepository.insert(
                            rule.copy(order = tagGroupRuleRepository.getMaxOrder())
                        )
                    }
                }
                !patternEnabled && existingRule != null -> {
                    tagGroupRuleRepository.delete(existingRule)
                }
            }
        }.onFinally {
            finally?.invoke()
        }
    }

    fun addGroup(
        groupName: String,
        bookSort: Int,
        enableRefresh: Boolean,
        isPrivate: Boolean,
        cover: String?,
        pattern: String? = null,
        finally: () -> Unit
    ) {
        execute {
            val groupId = bookGroupRepository.getUnusedId()
            val bookGroup = BookGroup(
                groupId = groupId,
                groupName = groupName,
                cover = cover,
                bookSort = bookSort,
                enableRefresh = enableRefresh,
                isPrivate = isPrivate,
                order = bookGroupRepository.getMaxOrder().plus(1)
            )
            bookGroupRepository.getByID(groupId) ?: removeBookGroupAssignmentUseCase.execute(groupId)
            bookGroupRepository.insert(bookGroup)
            if (!pattern.isNullOrBlank()) {
                val tagRule = TagGroupRule(
                    groupName = groupName,
                    pattern = pattern,
                    order = tagGroupRuleRepository.getMaxOrder()
                )
                tagGroupRuleRepository.insert(tagRule)
            }
        }.onFinally {
            finally()
        }
    }

    fun delGroup(bookGroup: BookGroup, finally: () -> Unit) {
        execute {
            bookGroupRepository.delete(bookGroup)
            removeBookGroupAssignmentUseCase.execute(bookGroup.groupId)
        }.onFinally {
            finally()
        }
    }

    fun clearCover(bookGroup: BookGroup, finally: () -> Unit) {
        execute {
            bookGroupRepository.clearCover(bookGroup.groupId)
        }.onFinally {
            finally()
        }
    }

}

