package io.github.magisk317.forward.sender

import io.github.magisk317.forward.sender.result.QqBotResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class QqBotResultTest {
    @Test
    fun decodesAccessTokenAndNumericExpiryFromWireNames() {
        val result = SenderWireJson.decodeOrNull<QqBotResult>(
            """{"access_token":"token-value","expires_in":7200}""",
        )

        assertEquals("token-value", result?.accessToken)
        assertEquals(7200L, result?.expiresIn)
    }

    @Test
    fun decodesBothErrorResponseShapes() {
        val trpc = SenderWireJson.decodeOrNull<QqBotResult>(
            """{"code":100007,"message":"appid invalid"}""",
        )
        val api = SenderWireJson.decodeOrNull<QqBotResult>(
            """{"err_code":40034100,"msg":"rate limited"}""",
        )

        assertEquals(100007L, trpc?.effectiveErrorCode)
        assertEquals("appid invalid", trpc?.effectiveMessage)
        assertEquals(40034100L, api?.effectiveErrorCode)
        assertEquals("rate limited", api?.effectiveMessage)
    }

    @Test
    fun rejectsFailedTokenResponseWithoutEchoingRawBody() {
        val error = assertThrows(IllegalStateException::class.java) {
            QqBotUtils.parseAccessTokenResponse(
                """{"code":100007,"message":"appid invalid","clientSecret":"must-not-appear"}""",
                200,
                "OK",
            )
        }

        assertFalse(error.message.orEmpty().contains("must-not-appear"))
    }

    @Test
    fun targetPathAcceptsOnlyKnownTypes() {
        assertEquals("v2/groups/group-open-id/messages", QqBotUtils.targetPath("group", "group-open-id"))
        assertEquals("v2/users/user-open-id/messages", QqBotUtils.targetPath("USER", "user-open-id"))
        assertThrows(IllegalArgumentException::class.java) {
            QqBotUtils.targetPath("other", "target-id")
        }
    }
}
