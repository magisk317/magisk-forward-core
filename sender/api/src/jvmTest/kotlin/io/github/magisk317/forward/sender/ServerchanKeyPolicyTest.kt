package io.github.magisk317.forward.sender

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class ServerchanKeyPolicyTest {
    @Test
    fun maxKey_routesToMaxHost_andTrimsInput() {
        assertEquals(
            "https://123.max.ft07.com/scx-123-secret.send",
            ServerchanKeyPolicy.buildRequestUrl("  scx-123-secret  "),
        )
    }

    @Test
    fun maxKey_preservesCaseAndSupportsTwentyDigitUid() {
        val key = "scx-12345678901234567890-AbC"
        assertEquals("https://12345678901234567890.max.ft07.com/$key.send", ServerchanKeyPolicy.buildRequestUrl(key))
    }

    @Test
    fun maxKey_rejectsMalformedValues_withoutLeakingKey() {
        listOf("scx-0-secret", "scx-abc-secret", "scx-1", "scx-1-").forEach { key ->
            val error = assertThrows(IllegalArgumentException::class.java) { ServerchanKeyPolicy.buildRequestUrl(key) }
            assertFalse(error.message.orEmpty().contains(key))
        }
    }

    @Test
    fun sctpKey_routesToSctpHost() {
        assertEquals(
            "https://123.push.ft07.com/send/sctp123t-token.send",
            ServerchanKeyPolicy.buildRequestUrl("sctp123t-token"),
        )
    }

    @Test
    fun sctpKey_rejectsMalformedValues_insteadOfFallingBack() {
        listOf("sctp-token", "sctp123", "sctp123t").forEach { key ->
            assertThrows(IllegalArgumentException::class.java) { ServerchanKeyPolicy.buildRequestUrl(key) }
        }
    }

    @Test
    fun turboKey_keepsLegacyRoute() {
        assertEquals("https://sctapi.ftqq.com/SCT-token.send", ServerchanKeyPolicy.buildRequestUrl("SCT-token"))
    }

    @Test
    fun blankKey_isRejected() {
        assertThrows(IllegalArgumentException::class.java) { ServerchanKeyPolicy.buildRequestUrl("  ") }
    }

    @Test
    fun redaction_hidesKeyForAllRoutes() {
        listOf(
            "https://123.max.ft07.com/scx-123-secret.send",
            "https://123.push.ft07.com/send/sctp123t-secret.send",
            "https://sctapi.ftqq.com/SCT-secret.send",
        ).forEach { url ->
            val redacted = ServerchanKeyPolicy.redactRequestUrl(url)
            assertFalse(redacted.contains("secret"))
            assertEquals(true, redacted.contains("***.send"))
        }
    }
}
