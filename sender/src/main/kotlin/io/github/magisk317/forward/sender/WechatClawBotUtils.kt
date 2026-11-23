package io.github.magisk317.forward.sender

import io.github.magisk317.forward.engine.model.MsgInfo
import io.github.magisk317.forward.net.RelayHttpClients
import io.github.magisk317.forward.sender.config.WechatClawBotSetting
import io.github.magisk317.forward.sender.result.WechatClawBotResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URI
import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Client for the WeChat ClawBot iLink bot protocol (ilinkai.weixin.qq.com), reverse-read
 * from the official MIT plugin github.com/Tencent/openclaw-weixin. WeChat ships no public
 * developer documentation for this protocol and the plugin is still gray-released, so
 * field names mirror the plugin's api.ts exactly and the channel stays opt-in.
 *
 * Binding is per WeChat account: the user scans a QR inside 我 > 设置 > 插件 > 微信ClawBot,
 * the status long-poll then yields a bot_token plus the bound iLink user id. Only 1:1
 * personal chat is supported and active pushes are rate limited (~7 messages / 5 min).
 */
object WechatClawBotUtils {
    private const val TAG = "WechatClawBotUtils"
    private const val DEFAULT_BASE_URL = "https://ilinkai.weixin.qq.com"
    private const val ILINK_APP_ID = "bot"
    private const val ILINK_APP_CLIENT_VERSION = "196608"
    private const val CHANNEL_VERSION = "xinyi-relay"
    private const val BOT_AGENT = "xinyi-relay"
    private const val JSON_MEDIA_TYPE = "application/json; charset=utf-8"
    private const val QR_BOT_TYPE = "3"
    private const val QR_POLL_TIMEOUT_MS = 40_000L
    private const val KEEPALIVE_MAX_AGE_MS = 4 * 60 * 1000L
    private const val KEEPALIVE_TIMEOUT_MS = 10_000L
    private const val SEND_TIMEOUT_MS = 15_000L
    private const val STALE_TOKEN_ERRCODE = -14L
    private const val RATE_LIMIT_ERRCODE = -2L
    private const val RATE_LIMIT_WINDOW_MS = 5 * 60 * 1000L
    private const val RATE_LIMIT_MAX_SENDS = 7
    private const val MAX_TEXT_CHARS = 4000
    private const val MESSAGE_TYPE_BOT = 2
    private const val ITEM_TYPE_TEXT = 1
    private const val NANOS_PER_MILLISECOND = 1_000_000L
    private const val HTTPS_PORT = 443

    private val sendLimiter = WechatClawBotRateLimiter(RATE_LIMIT_MAX_SENDS, RATE_LIMIT_WINDOW_MS)
    private val lastKeepAliveAt = mutableMapOf<String, Long>()

    suspend fun sendMsg(setting: WechatClawBotSetting, msgInfo: MsgInfo) {
        SenderTelemetry.trace(
            senderType = "wechat_clawbot",
            stage = "wechat_clawbot_send",
        ) {
            val token = setting.botToken
            val toUser = setting.ilinkUserId
            if (token.isBlank() || toUser.isBlank()) {
                throw IllegalStateException("微信 ClawBot 未完成扫码绑定")
            }
            val apiBaseUrl = normalizeApiBaseUrl(setting.apiBaseUrl)
            ensureSessionFresh(token, apiBaseUrl)
            val title = SenderTemplateRenderer.renderTitle(setting.titleTemplate, msgInfo)
            val text = "$title\n${msgInfo.content}".take(MAX_TEXT_CHARS)
            val payload = SenderWireJson.encode(
                buildJsonObject {
                    putJsonObject("msg") {
                        put("from_user_id", "")
                        put("to_user_id", toUser)
                        put("message_type", MESSAGE_TYPE_BOT)
                        putJsonArray("item_list") {
                            add(
                                buildJsonObject {
                                    put("type", ITEM_TYPE_TEXT)
                                    putJsonObject("text_item") {
                                        put("text", text)
                                    }
                                },
                            )
                        }
                    }
                    putJsonObject("base_info") {
                        put("channel_version", CHANNEL_VERSION)
                        put("bot_agent", BOT_AGENT)
                    }
                },
            )
            awaitSendSlot(token)
            val raw = request("POST", "ilink/bot/sendmessage", payload, token, SEND_TIMEOUT_MS, apiBaseUrl)
            val result = parseSendResponse(raw)
            if (result == null) {
                SLog.i(TAG, "WeChat ClawBot send success (empty body)")
            } else {
                SLog.i(TAG, "WeChat ClawBot send success: messageId=${result.messageId}")
            }
        }
    }

    /** Fetches a bind QR code; [currentToken] (when bound) is advertised so the server can skip "already bound" states. */
    suspend fun fetchQrCode(
        currentToken: String = "",
        baseUrl: String = DEFAULT_BASE_URL,
    ): WechatClawBotResult {
        val payload = SenderWireJson.encode(
            buildJsonObject {
                putJsonArray("local_token_list") {
                    if (currentToken.isNotBlank()) {
                        add(JsonPrimitive(currentToken))
                    }
                }
            },
        )
        val raw = request(
            "POST",
            "ilink/bot/get_bot_qrcode?bot_type=$QR_BOT_TYPE",
            payload,
            null,
            QR_POLL_TIMEOUT_MS,
            normalizeApiBaseUrl(baseUrl),
        )
        val result = SenderWireJson.decodeOrNull<WechatClawBotResult>(raw.orEmpty())
            ?: throw IllegalStateException("微信 ClawBot 获取二维码失败: 响应解析失败")
        if (result.qrcode.isBlank() || result.qrcodeImgContent.isBlank()) {
            throw IllegalStateException("微信 ClawBot 获取二维码失败: ${result.errmsg.ifBlank { "响应缺少二维码" }}")
        }
        return result
    }

    /** Long-polls the QR status; pass [verifyCode] when the server asks for the phone PIN. */
    suspend fun pollQrStatus(
        qrcode: String,
        verifyCode: String? = null,
        baseUrl: String = DEFAULT_BASE_URL,
    ): WechatClawBotResult {
        var endpoint = "ilink/bot/get_qrcode_status?qrcode=${SenderSigning.urlEncode(qrcode)}"
        if (!verifyCode.isNullOrBlank()) {
            endpoint += "&verify_code=${SenderSigning.urlEncode(verifyCode)}"
        }
        val raw = request("GET", endpoint, null, null, QR_POLL_TIMEOUT_MS, normalizeApiBaseUrl(baseUrl))
        return SenderWireJson.decodeOrNull<WechatClawBotResult>(raw.orEmpty())
            ?: throw IllegalStateException("微信 ClawBot 二维码状态解析失败")
    }

    /**
     * Lazy keep-alive: the reference implementation runs a continuous getupdates long-poll
     * loop because it also receives messages; this channel only sends, so it proves session
     * liveness on demand before a push that follows an idle gap. A stale token (-14) fails
     * fast with a rebind hint instead of silently retrying.
     */
    private suspend fun ensureSessionFresh(token: String, baseUrl: String) {
        val now = System.nanoTime() / 1_000_000L
        val last = synchronized(lastKeepAliveAt) { lastKeepAliveAt[token] }
        if (last != null && now - last < KEEPALIVE_MAX_AGE_MS) return
        val payload = SenderWireJson.encode(
            buildJsonObject {
                put("get_updates_buf", "")
                putJsonObject("base_info") {
                    put("channel_version", CHANNEL_VERSION)
                    put("bot_agent", BOT_AGENT)
                }
            },
        )
        val raw = try {
            request("POST", "ilink/bot/getupdates", payload, token, KEEPALIVE_TIMEOUT_MS, baseUrl)
        } catch (e: IOException) {
            // Long-poll timeouts and transient network errors prove nothing; do not block
            // the actual send on them.
            SLog.w(TAG, "Keep-alive inconclusive: ${e.javaClass.simpleName}")
            return
        }
        if (raw.isNullOrBlank()) {
            throw IllegalStateException("微信 ClawBot 会话检查返回空响应")
        }
        val result = SenderWireJson.decodeOrNull<WechatClawBotResult>(raw)
            ?: throw IllegalStateException("微信 ClawBot 会话检查响应解析失败")
        if (result.ret == STALE_TOKEN_ERRCODE || result.errcode == STALE_TOKEN_ERRCODE) {
            throw IllegalStateException("微信 ClawBot 绑定已失效，请重新扫码绑定")
        }
        if (result.ret == null && result.errcode == null) {
            throw IllegalStateException("微信 ClawBot 会话检查响应缺少状态")
        }
        synchronized(lastKeepAliveAt) { lastKeepAliveAt[token] = System.nanoTime() / NANOS_PER_MILLISECOND }
    }

    private suspend fun awaitSendSlot(token: String) {
        while (true) {
            val nowMs = System.nanoTime() / NANOS_PER_MILLISECOND
            val waitMs = sendLimiter.reserve(token, nowMs)
            if (waitMs == 0L) return
            delay(waitMs)
        }
    }

    internal fun parseSendResponse(raw: String?): WechatClawBotResult? {
        if (raw.isNullOrBlank()) return null
        val result = SenderWireJson.decodeOrNull<WechatClawBotResult>(raw)
            ?: throw IllegalStateException("微信 ClawBot 发送响应解析失败")
        val ret = result.ret ?: 0L
        val errcode = result.errcode ?: 0L
        if (result.ret == null && result.errcode == null && result.messageId.isBlank()) {
            throw IllegalStateException("微信 ClawBot 发送响应缺少送达状态")
        }
        if (ret != 0L || errcode != 0L) {
            throw IllegalStateException("微信 ClawBot 发送失败: ${describeError(ret, errcode, result.errmsg)}")
        }
        return result
    }

    private fun describeError(ret: Long, errcode: Long, errmsg: String?): String {
        val base = errmsg?.takeIf { it.isNotBlank() } ?: "未知错误"
        return when {
            errcode == STALE_TOKEN_ERRCODE || ret == STALE_TOKEN_ERRCODE ->
                "$base (errcode=$errcode)，绑定已失效，请重新扫码绑定"
            errcode == RATE_LIMIT_ERRCODE ->
                "$base (errcode=$errcode)，主动消息频控（约 7 条/5 分钟）"
            else -> "$base (ret=$ret errcode=$errcode)"
        }
    }

    private suspend fun request(
        method: String,
        endpoint: String,
        body: String? = null,
        token: String? = null,
        timeoutMs: Long = SEND_TIMEOUT_MS,
        baseUrl: String = DEFAULT_BASE_URL,
    ): String? = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url("${normalizeApiBaseUrl(baseUrl)}/$endpoint")
        builder.header("Content-Type", JSON_MEDIA_TYPE)
        builder.header("AuthorizationType", "ilink_bot_token")
        builder.header("iLink-App-Id", ILINK_APP_ID)
        builder.header("iLink-App-ClientVersion", ILINK_APP_CLIENT_VERSION)
        builder.header("X-WECHAT-UIN", randomWechatUin())
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        if (body != null) {
            builder.post(body.toRequestBody(JSON_MEDIA_TYPE.toMediaType()))
        } else {
            builder.get()
        }
        val client = RelayHttpClients.newBuilder()
            .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .build()
        client.newCall(builder.build()).execute().use { response ->
            val raw = response.body.string()
            if (!response.isSuccessful) {
                SLog.e(TAG, "Request failed: $method ${endpoint.substringBefore('?')} http=${response.code}")
                throw IllegalStateException("微信 ClawBot 请求失败: HTTP ${response.code} ${response.message}")
            }
            raw
        }
    }

    internal fun normalizeApiBaseUrl(value: String): String {
        val candidate = value.trim().trimEnd('/').ifBlank { DEFAULT_BASE_URL }
        val uri = runCatching { URI(candidate) }.getOrNull()
            ?: throw IllegalArgumentException("微信 ClawBot API 地址无效")
        val host = uri.host?.lowercase()
        val trustedHost = host == "weixin.qq.com" || host?.endsWith(".weixin.qq.com") == true
        if (uri.scheme != "https" || !trustedHost || uri.userInfo != null ||
            uri.rawPath !in listOf("", "/") || uri.query != null || uri.fragment != null ||
            uri.port !in listOf(-1, HTTPS_PORT)
        ) {
            throw IllegalArgumentException("微信 ClawBot API 地址必须是 HTTPS 微信域名")
        }
        return "https://$host"
    }

    /** Mirrors the plugin: random uint32 rendered as a decimal string, then base64. */
    private fun randomWechatUin(): String {
        val decimal = Random.nextLong(0L, 1L shl 32).toString()
        return Base64.getEncoder().encodeToString(decimal.toByteArray(Charsets.UTF_8))
    }
}
