package io.novelia.app.data.novelia.auth

import io.novelia.app.data.novelia.api.UnauthorizedHandler
import io.novelia.app.domain.novelia.NoveliaAuthRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 业务 API 401 / token 失效时：用 refreshToken 换新 access；失败则清会话。
 * 并发请求共用一把锁，避免重复 refresh。
 */
class NoveliaTokenRefresher(
    private val sessionStore: NoveliaSessionStore,
    private val authRepository: NoveliaAuthRepository,
) : UnauthorizedHandler {

    private val mutex = Mutex()

    override suspend fun onUnauthorized(failedAccessToken: String): String? = mutex.withLock {
        val session = sessionStore.getSession() ?: return null
        // 并发里已有人刷过：直接用新 token 重试
        if (session.accessToken != failedAccessToken) {
            return session.accessToken.takeIf { it.isNotBlank() }
        }
        val refresh = session.refreshToken?.takeIf { it.isNotBlank() } ?: run {
            sessionStore.clearSession()
            return null
        }
        return runCatching {
            authRepository.refresh(refresh).accessToken.takeIf { it.isNotBlank() }
        }.getOrElse {
            sessionStore.clearSession()
            null
        }
    }
}
