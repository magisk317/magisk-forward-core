package io.github.magisk317.forward.sender

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WechatClawBotQrResultTest {
    @Test
    fun scannedAfterPinResumesPolling() {
        assertEquals(
            WechatClawBotQrAction.RESUME_POLLING,
            WechatClawBotQrResult(status = "scaned").action,
        )
    }

    @Test
    fun reportsPinAndTerminalQrStates() {
        assertEquals(
            WechatClawBotQrAction.REQUEST_PIN,
            WechatClawBotQrResult(status = "confirmed_but_need_verifycode").action,
        )
        assertEquals(WechatClawBotQrAction.COMPLETE, WechatClawBotQrResult(status = "confirmed").action)
        assertEquals(WechatClawBotQrAction.EXPIRED, WechatClawBotQrResult(status = "expired").action)
        assertEquals(WechatClawBotQrAction.PIN_BLOCKED, WechatClawBotQrResult(status = "verify_code_blocked").action)
        assertEquals(WechatClawBotQrAction.ALREADY_BOUND, WechatClawBotQrResult(status = "binded_redirect").action)
        assertEquals(WechatClawBotQrAction.REDIRECT, WechatClawBotQrResult(status = "scaned_but_redirect").action)
    }
}
