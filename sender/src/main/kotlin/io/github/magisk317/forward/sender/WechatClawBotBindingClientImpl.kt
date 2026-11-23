package io.github.magisk317.forward.sender

import io.github.magisk317.forward.sender.result.WechatClawBotResult

internal object WechatClawBotBindingClientImpl : WechatClawBotBindingClient {
    override suspend fun fetchQrCode(currentToken: String, baseUrl: String): WechatClawBotQrResult =
        WechatClawBotUtils.fetchQrCode(currentToken, baseUrl).toQrResult()

    override suspend fun pollQrStatus(qrcode: String, verifyCode: String?, baseUrl: String): WechatClawBotQrResult =
        WechatClawBotUtils.pollQrStatus(qrcode, verifyCode, baseUrl).toQrResult()

    private fun WechatClawBotResult.toQrResult() = WechatClawBotQrResult(
        qrcode = qrcode,
        qrcodeImgContent = qrcodeImgContent,
        status = status,
        botToken = botToken,
        ilinkUserId = ilinkUserId,
        baseUrl = baseurl.takeIf { it.isNotBlank() }
            ?.let { WechatClawBotUtils.normalizeApiBaseUrl(it) }
            .orEmpty(),
        redirectHost = redirectHost.takeIf { it.isNotBlank() }
            ?.let {
                val url = if (it.startsWith("https://")) it else "https://$it"
                WechatClawBotUtils.normalizeApiBaseUrl(url).removePrefix("https://")
            }
            .orEmpty(),
        errmsg = errmsg,
    )
}
