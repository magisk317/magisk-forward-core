package io.github.magisk317.forward.sender

import kotlinx.serialization.Serializable as KotlinSerializable

enum class WechatClawBotQrAction {
    WAIT,
    RESUME_POLLING,
    REQUEST_PIN,
    COMPLETE,
    EXPIRED,
    PIN_BLOCKED,
    ALREADY_BOUND,
    REDIRECT,
}

/**
 * Result of one WeChat ClawBot bind step: either a QR to display, a status, or the
 * terminal "confirmed" state carrying the bot token and bound user id.
 */
@KotlinSerializable
data class WechatClawBotQrResult(
    val qrcode: String = "",
    val qrcodeImgContent: String = "",
    val status: String = "",
    val botToken: String = "",
    val ilinkUserId: String = "",
    val baseUrl: String = "",
    val redirectHost: String = "",
    val errmsg: String = "",
) {
    val action: WechatClawBotQrAction
        get() = when (status) {
            "scaned" -> WechatClawBotQrAction.RESUME_POLLING
            "confirmed" -> WechatClawBotQrAction.COMPLETE
            "expired" -> WechatClawBotQrAction.EXPIRED
            "need_verifycode", "confirmed_but_need_verifycode" -> WechatClawBotQrAction.REQUEST_PIN
            "verify_code_blocked" -> WechatClawBotQrAction.PIN_BLOCKED
            "binded_redirect" -> WechatClawBotQrAction.ALREADY_BOUND
            "scaned_but_redirect" -> WechatClawBotQrAction.REDIRECT
            else -> WechatClawBotQrAction.WAIT
        }
}

/**
 * Binding surface of the WeChat ClawBot channel. The implementation (undocumented iLink
 * protocol) lives in the sender module; the UI layer reaches it through this contract so
 * mobile features keep depending on :magisk-forward-core:sender:api only.
 */
interface WechatClawBotBindingClient {
    suspend fun fetchQrCode(currentToken: String, baseUrl: String): WechatClawBotQrResult

    suspend fun pollQrStatus(qrcode: String, verifyCode: String?, baseUrl: String): WechatClawBotQrResult
}

object WechatClawBotBindingProvider {
    @Volatile
    private var instance: WechatClawBotBindingClient? = null

    /** Register the binding implementation. Called during sender runtime installation. */
    fun install(client: WechatClawBotBindingClient) {
        instance = client
    }

    val isInstalled: Boolean get() = instance != null

    fun get(): WechatClawBotBindingClient =
        instance ?: throw IllegalStateException("微信 ClawBot 绑定客户端未初始化")
}
