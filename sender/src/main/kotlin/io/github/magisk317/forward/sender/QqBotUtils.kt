package io.github.magisk317.forward.sender

import io.github.magisk317.forward.engine.model.MsgInfo
import io.github.magisk317.forward.net.RelayHttpClients
import io.github.magisk317.forward.sender.config.QqBotSetting
import io.github.magisk317.forward.sender.result.QqBotResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

object QqBotUtils {
    private const val TAG = "QqBotUtils"
    private const val TOKEN_URL = "https://api.bot.qq.com/app/getAppAccessToken"
    private const val API_BASE_URL = "https://api.bot.qq.com"
    private const val JSON_MEDIA_TYPE = "application/json; charset=utf-8"
    private const val TOKEN_EXPIRY_BUFFER_SECONDS = 120L
    private const val DEFAULT_TOKEN_EXPIRY_SECONDS = 7200L
    private const val HEX_BYTE_WIDTH = 2
    private const val BYTE_MASK = 0xff
    private const val HTTP_UNAUTHORIZED = 401
    private const val HTTP_FORBIDDEN = 403
    private const val MSG_TYPE_TEXT = 0
    private const val MSG_TYPE_MARKDOWN = 2

    private data class TokenCache(
        val token: String,
        val expiresAt: Long,
        val credentialFingerprint: String,
    )
    internal data class AccessToken(val token: String, val expiresInSeconds: Long)

    private val tokenCache = ConcurrentHashMap<String, TokenCache>()

    /** 主动消息去重键：相同内容的连续通知（如重复验证码）不带自增 seq 会被平台去重丢弃。 */
    private val msgSeq = AtomicInteger(0)

    suspend fun sendMsg(setting: QqBotSetting, msgInfo: MsgInfo) {
        SenderTelemetry.trace(
            senderType = "qq_bot",
            stage = "qq_bot_send",
        ) {
            val token = accessToken(setting)
            sendMessage(setting, token, msgInfo)
        }
    }

    internal fun targetPath(targetType: String, targetId: String): String {
        require(targetId.isNotBlank()) { "QQ机器人目标 ID 不能为空" }
        val prefix = when (targetType.trim().lowercase()) {
            "user" -> "v2/users"
            "group" -> "v2/groups"
            else -> throw IllegalArgumentException("QQ机器人目标类型仅支持群聊或单聊")
        }
        return "$prefix/${SenderSigning.urlEncode(targetId)}/messages"
    }

    private suspend fun accessToken(setting: QqBotSetting): String = withContext(Dispatchers.IO) {
        val credentialFingerprint = credentialFingerprint(setting.appSecret)
        val cached = tokenCache[setting.appId]
        if (cached?.credentialFingerprint == credentialFingerprint && cached.expiresAt > System.currentTimeMillis()) {
            return@withContext cached.token
        }
        if (cached != null && cached.credentialFingerprint != credentialFingerprint) {
            tokenCache.remove(setting.appId, cached)
        }
        val payload = SenderWireJson.encode(
            buildJsonObject {
                put("appId", setting.appId)
                put("clientSecret", setting.appSecret)
            },
        )
        val request = Request.Builder()
            .url(TOKEN_URL)
            .post(payload.toRequestBody(JSON_MEDIA_TYPE.toMediaType()))
            .build()
        val (raw, httpCode, httpMessage) = RelayHttpClients.default.newCall(request).execute().use { response ->
            Triple(response.body.string(), response.code, response.message)
        }
        val accessToken = parseAccessTokenResponse(raw, httpCode, httpMessage)
        tokenCache[setting.appId] = TokenCache(
            token = accessToken.token,
            expiresAt = System.currentTimeMillis() +
                (accessToken.expiresInSeconds - TOKEN_EXPIRY_BUFFER_SECONDS).coerceAtLeast(0L) * 1000,
            credentialFingerprint = credentialFingerprint,
        )
        accessToken.token
    }

    private fun credentialFingerprint(secret: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(secret.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte ->
            (byte.toInt() and BYTE_MASK).toString(16).padStart(HEX_BYTE_WIDTH, '0')
        }
    }

    internal fun parseAccessTokenResponse(raw: String, httpCode: Int, httpMessage: String): AccessToken {
        val result = SenderWireJson.decodeOrNull<QqBotResult>(raw)
        val token = result?.accessToken.orEmpty()
        val errorCode = result?.effectiveErrorCode ?: 0L
        if (httpCode !in 200..299 || token.isBlank() || errorCode != 0L) {
            SLog.e(TAG, "Fetch token failed: http=$httpCode code=$errorCode")
            val reason = if (httpCode !in 200..299) {
                "HTTP $httpCode $httpMessage"
            } else {
                "响应缺少有效 access_token (code=$errorCode)"
            }
            throw IllegalStateException("QQ机器人获取 token 失败: $reason")
        }
        return AccessToken(
            token = token,
            expiresInSeconds = result?.expiresIn?.takeIf { it > 0L } ?: DEFAULT_TOKEN_EXPIRY_SECONDS,
        )
    }

    private suspend fun sendMessage(setting: QqBotSetting, token: String, msgInfo: MsgInfo) {
        val title = SenderTemplateRenderer.renderTitle(setting.titleTemplate, msgInfo)
        val text = "$title\n${msgInfo.content}"
        val msgType = if (setting.msgType.equals("markdown", ignoreCase = true)) {
            MSG_TYPE_MARKDOWN
        } else {
            MSG_TYPE_TEXT
        }
        val payload = SenderWireJson.encode(
            buildJsonObject {
                put("msg_type", msgType)
                put("msg_seq", msgSeq.incrementAndGet())
                if (msgType == MSG_TYPE_MARKDOWN) {
                    putJsonObject("markdown") {
                        put("content", text)
                    }
                } else {
                    put("content", text)
                }
            },
        )
        val path = targetPath(setting.targetType, setting.targetId)
        val request = Request.Builder()
            .url("$API_BASE_URL/$path")
            .header("Authorization", "QQBot $token")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE.toMediaType()))
            .build()
        withContext(Dispatchers.IO) {
            RelayHttpClients.default.newCall(request).execute().use { response ->
                val raw = response.body.string()
                val result = SenderWireJson.decodeOrNull<QqBotResult>(raw)
                val errCode = result?.effectiveErrorCode ?: 0L
                if (!response.isSuccessful || errCode != 0L) {
                    if (response.code == HTTP_UNAUTHORIZED || response.code == HTTP_FORBIDDEN) {
                        tokenCache.remove(setting.appId)
                    }
                    val message = result?.effectiveMessage
                    SLog.e(TAG, "Send failed: http=${response.code} errCode=$errCode message=$message")
                    throw IllegalStateException("QQ机器人发送失败: ${describeError(errCode, message)}")
                }
                if (result == null) {
                    throw IllegalStateException("QQ机器人发送失败: 响应解析失败")
                }
                if (result.id.isBlank() && result.timestamp.isBlank()) {
                    throw IllegalStateException("QQ机器人发送失败: 响应缺少消息回执")
                }
                SLog.i(TAG, "QQ bot send success: id=${result.id}")
            }
        }
    }

    private fun describeError(errCode: Long, message: String?): String {
        val hint = when (errCode) {
            40034100L -> "主动消息超过频控（未认证 30 条/分钟；单群 20 条/分钟、1000 条/天），请降低发送频率"
            40034101L, 40054003L -> "机器人不在该群内，请先将机器人添加进群"
            40034105L -> "主动消息无权限，请检查机器人权限设置"
            40054007L -> "消息长度超限，请缩短内容"
            40054010L -> "消息包含不允许发送的 URL"
            else -> null
        }
        val base = message.orEmpty().ifBlank { "未知错误" }
        return if (hint.isNullOrBlank()) "$base (err_code=$errCode)" else "$base (err_code=$errCode)，$hint"
    }
}
