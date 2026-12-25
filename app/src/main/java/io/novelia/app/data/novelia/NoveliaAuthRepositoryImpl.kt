package io.novelia.app.data.novelia

import io.novelia.app.data.novelia.api.LoginRequestDto
import io.novelia.app.data.novelia.api.LoginResponseDto
import io.novelia.app.data.novelia.api.NoveliaApiConfig
import io.novelia.app.data.novelia.api.NoveliaHttpClient
import io.novelia.app.data.novelia.api.NoveliaHttpResponse
import io.novelia.app.data.novelia.api.OtpRequestDto
import io.novelia.app.data.novelia.api.AttentionStatusDto
import io.novelia.app.data.novelia.api.RegisterRequestDto
import io.novelia.app.data.novelia.api.ResetPasswordRequestDto
import io.novelia.app.data.novelia.api.toEpochMillis
import io.novelia.app.data.novelia.auth.NoveliaJwtClaims
import io.novelia.app.data.novelia.auth.NoveliaSessionStore
import io.novelia.app.domain.novelia.NoveliaAuthRepository
import io.novelia.app.domain.novelia.NoveliaAttentionStatus
import io.novelia.app.domain.novelia.NoveliaStrike
import io.novelia.app.domain.novelia.NoveliaStrikePage
import io.novelia.app.domain.novelia.NoveliaSession
import io.novelia.app.domain.novelia.NoveliaUser
import io.novelia.app.help.http.noveliaOkHttpClient
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

class NoveliaAuthRepositoryImpl(
    private val sessionStore: NoveliaSessionStore,
    authBaseUrl: String = NoveliaApiConfig.AuthBaseUrl,
    okHttpClient: OkHttpClient = noveliaOkHttpClient,
) : NoveliaAuthRepository {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; explicitNulls = false }

    // 认证域客户端必须带会话令牌：me/strikes 等已登录接口此前未附 Authorization
    // 被服务端 401「缺少访问令牌」。不接 unauthorizedHandler（NoveliaTokenRefresher
    // 反向依赖本仓库会成环）；令牌过期由其他 Novelia 域调用的刷新链兜底。
    private val httpClient = NoveliaHttpClient(
        baseUrl = authBaseUrl,
        okHttpClient = okHttpClient,
        tokenProvider = sessionStore,
    )

    override suspend fun login(username: String, password: String): NoveliaSession {
        val request = json.encodeToString(
            LoginRequestDto.serializer(),
            LoginRequestDto(username, password, NoveliaApiConfig.AppId),
        )
        val response = httpClient.postTextResponse("auth/login", body = request)
        val session = parseAuthResponse(response)
        sessionStore.saveSession(session)
        return session
    }

    override suspend fun register(
        username: String,
        password: String,
        email: String,
        otp: String,
    ): NoveliaSession {
        val request = json.encodeToString(
            RegisterRequestDto.serializer(),
            RegisterRequestDto(
                username = username,
                password = password,
                email = email,
                otp = otp,
                app = NoveliaApiConfig.AppId,
            ),
        )
        val response = httpClient.postTextResponse("auth/register", body = request)
        val session = parseAuthResponse(response)
        sessionStore.saveSession(session)
        return session
    }

    override suspend fun requestOtp(email: String, type: String, turnstileToken: String?) {
        val request = json.encodeToString(
            OtpRequestDto.serializer(),
            OtpRequestDto(email = email, type = type, turnstileToken = turnstileToken),
        )
        httpClient.postText("auth/otp/request", body = request)
    }

    override suspend fun getAttentionStatus(): NoveliaAttentionStatus {
        val raw = httpClient.getText("me/attention-status")
        val dto = json.decodeFromString(AttentionStatusDto.serializer(), raw)
        return NoveliaAttentionStatus(hasUnreadStrikes = dto.strikes?.hasUnread == true)
    }

    override suspend fun resetPassword(email: String, password: String, otp: String) {
        val request = json.encodeToString(
            ResetPasswordRequestDto.serializer(),
            ResetPasswordRequestDto(email = email, password = password, otp = otp),
        )
        httpClient.postText("auth/password/reset", body = request)
    }

    override suspend fun completeWebLogin(cookieHeader: String): NoveliaSession {
        require(cookieHeader.isNotBlank()) { "登录 Cookie 为空" }
        val response = httpClient.postTextWithCookie(
            path = "auth/refresh",
            cookie = cookieHeader,
            query = mapOf("app" to NoveliaApiConfig.AppId),
            body = null,
        )
        val session = parseAuthResponse(response, refreshTokenFromCookieHeader(cookieHeader))
        sessionStore.saveSession(session)
        return session
    }

    override suspend fun refresh(refreshToken: String): NoveliaSession {
        val response = httpClient.postTextWithCookie(
            path = "auth/refresh",
            cookie = "$REFRESH_TOKEN_COOKIE=$refreshToken",
            query = mapOf("app" to NoveliaApiConfig.AppId),
            body = null,
        )
        val session = parseAuthResponse(response, refreshToken)
        sessionStore.saveSession(session)
        return session
    }

    override suspend fun logout() {
        sessionStore.clearSession()
    }

    override suspend fun listStrikes(page: Int): NoveliaStrikePage {
        val raw = httpClient.getText(
            "me/strikes",
            mapOf("page" to (page + 1).coerceAtLeast(1).toString(), "page_size" to "20"),
        )
        val dto = json.decodeFromString(io.novelia.app.data.novelia.api.StrikePageDto.serializer(), raw)
        return NoveliaStrikePage(
            total = dto.total,
            latestStrikeId = dto.latestStrikeId,
            items = dto.items.map {
                NoveliaStrike(
                    id = it.id,
                    reason = it.reason,
                    evidence = it.evidence,
                    point = it.point,
                    createdAt = it.createdAt.toEpochMillis(),
                    revokedAt = it.revokedAt.toEpochMillis(),
                )
            },
        )
    }

    override suspend fun markStrikesRead(throughId: Long) {
        httpClient.putText("me/strikes/read-state", "{\"throughId\":$throughId}")
    }

    private fun parseAuthResponse(
        response: NoveliaHttpResponse,
        fallbackRefreshToken: String? = null,
    ): NoveliaSession {
        val raw = response.body
        val refreshToken = response.cookies[REFRESH_TOKEN_COOKIE]
            ?.takeIf(String::isNotBlank)
            ?: fallbackRefreshToken?.takeIf(String::isNotBlank)
        val trimmed = raw.trim().removeSurrounding("\"")
        if (looksLikeJwt(trimmed)) {
            val claims = NoveliaJwtClaims.parse(trimmed)
            return NoveliaSession(
                accessToken = trimmed,
                refreshToken = refreshToken,
                user = claims?.toUser(),
                expiresAtMillis = claims?.expiresAtMillis,
            )
        }
        val dto = json.decodeFromString(LoginResponseDto.serializer(), raw)
        val token = dto.accessToken ?: dto.token
            ?: error("登录响应缺少 token")
        val claims = NoveliaJwtClaims.parse(token)
        return NoveliaSession(
            accessToken = token,
            refreshToken = dto.refreshToken ?: refreshToken,
            user = claims?.toUser(dto.user?.username ?: jwtSubject(token))?.copy(
                id = dto.user?.id ?: claims.userId ?: claims.subject,
                displayName = dto.user?.displayName,
                avatar = dto.user?.avatar,
            ) ?: dto.user?.let {
                NoveliaUser(
                    id = it.id,
                    username = it.username,
                    displayName = it.displayName,
                    avatar = it.avatar,
                )
            },
            expiresAtMillis = claims?.expiresAtMillis,
        )
    }

    companion object {
        fun looksLikeJwt(value: String): Boolean {
            val parts = value.split('.')
            return parts.size == 3 && parts.all { it.isNotBlank() }
        }

        fun jwtSubject(token: String): String? = NoveliaJwtClaims.subject(token)

        private const val REFRESH_TOKEN_COOKIE = "refresh-token"
    }

    private fun refreshTokenFromCookieHeader(cookieHeader: String): String? =
        cookieHeader.split(';')
            .map(String::trim)
            .firstOrNull { it.startsWith("$REFRESH_TOKEN_COOKIE=", ignoreCase = true) }
            ?.substringAfter('=')
            ?.takeIf(String::isNotBlank)
}

