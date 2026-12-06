package io.novelia.app.data.novelia.auth

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import io.novelia.app.domain.novelia.NoveliaUser
import io.novelia.app.domain.novelia.NoveliaUserRole
import java.util.Base64

/**
 * 只读解析 Novelia access token 的 JWT 载荷（不做签名校验，签名由服务端负责）。
 *
 * forum 服务端按 role 分级：banned 0 / restricted 1 / member 2 / trusted 3 / admin 4；
 * app 只用它决定「发帖分类选择器是否给出 announcements」（非管理员不可发布）。
 */
object NoveliaJwtClaims {
    const val ROLE_ADMIN = "admin"

    data class Parsed(
        val subject: String?,
        val userId: String?,
        val role: NoveliaUserRole?,
        val createdAtMillis: Long?,
        val issuedAtMillis: Long?,
        val expiresAtMillis: Long?,
    ) {
        fun toUser(fallbackUsername: String? = null): NoveliaUser = NoveliaUser(
            id = userId ?: subject,
            username = fallbackUsername ?: subject,
            role = role,
            createdAtMillis = createdAtMillis,
        )
    }

    fun subject(token: String): String? = claim(token, "sub")

    fun role(token: String): String? = claim(token, "role")

    fun isAdmin(token: String?): Boolean =
        role(token.orEmpty()) == ROLE_ADMIN

    fun parse(token: String): Parsed? = runCatching {
        val payload = token.split('.').getOrNull(1) ?: return null
        if (payload.isBlank()) return null
        val padded = payload + "=".repeat((4 - payload.length % 4) % 4)
        val jsonText = String(Base64.getUrlDecoder().decode(padded), Charsets.UTF_8)
        val json = Json.parseToJsonElement(jsonText).jsonObject
        Parsed(
            subject = json["sub"]?.jsonPrimitive?.contentOrNull,
            userId = json["uid"]?.jsonPrimitive?.contentOrNull,
            role = json["role"]?.jsonPrimitive?.contentOrNull?.let(NoveliaUserRole::fromClaim),
            createdAtMillis = epochMillis(json["crat"]?.jsonPrimitive?.contentOrNull),
            issuedAtMillis = epochMillis(json["iat"]?.jsonPrimitive?.contentOrNull),
            expiresAtMillis = epochMillis(json["exp"]?.jsonPrimitive?.contentOrNull),
        )
    }.getOrNull()

    private fun claim(token: String, name: String): String? = runCatching {
        val payload = token.split('.').getOrNull(1) ?: return null
        if (payload.isBlank()) return null
        val padded = payload + "=".repeat((4 - payload.length % 4) % 4)
        val jsonText = String(Base64.getUrlDecoder().decode(padded), Charsets.UTF_8)
        Json.parseToJsonElement(jsonText).jsonObject[name]?.jsonPrimitive?.content
    }.getOrNull()

    private fun epochMillis(value: String?): Long? = value?.toLongOrNull()?.let {
        if (it < 100_000_000_000L) it * 1000 else it
    }
}
