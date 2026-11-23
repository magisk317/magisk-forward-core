package io.github.magisk317.forward.sender

import io.github.magisk317.forward.sender.result.WechatClawBotResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class WechatClawBotResultTest {
    @Test
    fun decodesSnakeCaseQrAndAccountFields() {
        val result = SenderWireJson.decodeOrNull<WechatClawBotResult>(
            """
                {
                  "qrcode": "qr-id",
                  "qrcode_img_content": "https://ilinkai.weixin.qq.com/ilink/q/qr-id",
                  "status": "confirmed",
                  "bot_token": "bot-token",
                  "ilink_bot_id": "bot-id",
                  "ilink_user_id": "user-id",
                  "baseurl": "https://region.weixin.qq.com"
                }
            """.trimIndent(),
        )

        assertEquals("https://ilinkai.weixin.qq.com/ilink/q/qr-id", result?.qrcodeImgContent)
        assertEquals("bot-token", result?.botToken)
        assertEquals("bot-id", result?.ilinkBotId)
        assertEquals("user-id", result?.ilinkUserId)
        assertEquals("https://region.weixin.qq.com", result?.baseurl)
    }

    @Test
    fun decodesRedirectAndSendStatusWithoutInventingSuccessDefaults() {
        val redirect = SenderWireJson.decodeOrNull<WechatClawBotResult>(
            """{"status":"scaned_but_redirect","redirect_host":"region.weixin.qq.com"}""",
        )
        val send = SenderWireJson.decodeOrNull<WechatClawBotResult>(
            """{"ret":0,"message_id":"123"}""",
        )
        val emptyStatus = SenderWireJson.decodeOrNull<WechatClawBotResult>("{}")

        assertEquals("region.weixin.qq.com", redirect?.redirectHost)
        assertEquals(0L, send?.ret)
        assertEquals("123", send?.messageId)
        assertEquals(null, emptyStatus?.ret)
        assertEquals(null, emptyStatus?.errcode)
    }

    @Test
    fun acceptsEmptySuccessfulResponseAndRejectsUninformativeBody() {
        assertNull(WechatClawBotUtils.parseSendResponse(""))
        assertThrows(IllegalStateException::class.java) {
            WechatClawBotUtils.parseSendResponse("{}")
        }
    }

    @Test
    fun acceptsExplicitSuccessfulSendAndRejectsProtocolErrors() {
        val success = requireNotNull(WechatClawBotUtils.parseSendResponse("""{"ret":0,"message_id":"123"}"""))

        assertEquals("123", success.messageId)
        assertThrows(IllegalStateException::class.java) {
            WechatClawBotUtils.parseSendResponse("""{"ret":-14,"errmsg":"expired"}""")
        }
    }

    @Test
    fun acceptsOnlyHttpsWeixinHostsForRegionalApiBase() {
        assertEquals(
            "https://region.weixin.qq.com",
            WechatClawBotUtils.normalizeApiBaseUrl("https://region.weixin.qq.com/"),
        )
        assertThrows(IllegalArgumentException::class.java) {
            WechatClawBotUtils.normalizeApiBaseUrl("http://region.weixin.qq.com")
        }
        assertThrows(IllegalArgumentException::class.java) {
            WechatClawBotUtils.normalizeApiBaseUrl("https://weixin.qq.com.attacker.example")
        }
    }
}
