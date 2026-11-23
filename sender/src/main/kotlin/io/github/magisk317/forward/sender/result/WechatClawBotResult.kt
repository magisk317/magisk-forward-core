package io.github.magisk317.forward.sender.result

import androidx.annotation.Keep
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable as KotlinSerializable

/**
 * One union result covering every iLink bot endpoint:
 * - get_bot_qrcode: [qrcode] (polling id) + [qrcodeImgContent] (URL to render as QR)
 * - get_qrcode_status: [status] + [botToken] / [ilinkUserId] / [baseurl] once confirmed
 * - sendmessage / getupdates: [ret] / [errcode] / [errmsg] / [messageId]
 */
@Keep
@KotlinSerializable
data class WechatClawBotResult(
    val ret: Long? = null,
    val errcode: Long? = null,
    val errmsg: String = "",
    @SerialName("message_id")
    val messageId: String = "",
    val qrcode: String = "",
    @SerialName("qrcode_img_content")
    val qrcodeImgContent: String = "",
    val status: String = "",
    @SerialName("bot_token")
    val botToken: String = "",
    @SerialName("ilink_bot_id")
    val ilinkBotId: String = "",
    @SerialName("ilink_user_id")
    val ilinkUserId: String = "",
    @SerialName("baseurl")
    val baseurl: String = "",
    @SerialName("redirect_host")
    val redirectHost: String = "",
)
