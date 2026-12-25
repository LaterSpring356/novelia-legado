package io.novelia.app.data.novelia.auth

import io.novelia.app.data.novelia.api.NoveliaHttpException
import io.novelia.app.data.novelia.api.UnauthorizedHandler
import io.novelia.app.domain.novelia.NoveliaAuthRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

/**
 * 业务 API 401 / token 失效时：用 refreshToken 换新 access。
 * 仅服务端明确拒绝 refresh token 时清会话；网络异常保留登录态，等待下次重试。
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
        return try {
            authRepository.refresh(refresh).accessToken.takeIf { it.isNotBlank() }
        } catch (error: NoveliaHttpException) {
            if (error.statusCode == 401) {
                sessionStore.clearSession()
            }
            null
        } catch (_: IOException) {
            null
        }
    }
}
