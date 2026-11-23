package io.github.magisk317.forward.contract.constant

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ForwardingControlPlaneContractTest {

    @Test
    fun senderSubscription_usesStableLowercaseWireIdsAndMaskBits() {
        assertEquals(
            listOf("\"sms_code\"", "\"sms_plain\"", "\"app_notify\"", "\"call_notify\""),
            SenderSubscription.entries.map { Json.encodeToString(SenderSubscription.serializer(), it) },
        )
        assertEquals(
            0b1111,
            SenderSubscription.maskOf(SenderSubscription.entries.toSet()),
        )
        assertEquals(
            setOf(SenderSubscription.SMS_CODE, SenderSubscription.CALL_NOTIFY),
            SenderSubscription.fromMask(0b1001),
        )
    }

    @Test
    fun appSourceMode_hasThreeExplicitStates() {
        assertEquals(listOf("UNCONFIGURED", "ENABLED", "DISABLED"), AppSourceMode.entries.map { it.name })
    }
}
