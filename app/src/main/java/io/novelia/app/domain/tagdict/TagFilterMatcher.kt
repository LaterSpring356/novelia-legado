package io.novelia.app.domain.tagdict

object TagFilterMatcher {

    fun matches(
        tags: Collection<String>,
        include: Set<String>,
        exclude: Set<String>,
    ): Boolean {
        if (include.isNotEmpty() && !include.all { wanted -> tags.any { it.equals(wanted, ignoreCase = true) } }) {
            return false
        }
        if (exclude.any { blocked -> tags.any { it.equals(blocked, ignoreCase = true) } }) {
            return false
        }
        return true
    }
}
