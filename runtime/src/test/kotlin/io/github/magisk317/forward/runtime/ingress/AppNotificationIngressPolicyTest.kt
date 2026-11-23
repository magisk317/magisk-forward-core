package io.github.magisk317.forward.runtime.ingress

import io.github.magisk317.forward.contract.constant.AppSourceMode
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AppNotificationIngressPolicyTest {
    @Test
    fun `local-only category accepts unknown app for local processing`() {
        assertTrue(
            AppNotificationIngressPolicy.shouldAccept(
                packageName = "com.example.app",
                state = AppForwardingState(
                    sourceMode = AppSourceMode.UNCONFIGURED,
                    blocked = false,
                    ingressMode = AppIngressMode.LOCAL_ONLY,
                ),
            ),
        )
    }

    @Test
    fun `forward mode requires enabled source and ignores auto-input interception`() {
        assertFalse(
            AppNotificationIngressPolicy.shouldAccept(
                packageName = "com.example.app",
                state = AppForwardingState(AppSourceMode.UNCONFIGURED, blocked = false),
            ),
        )
        assertTrue(
            AppNotificationIngressPolicy.shouldAccept(
                packageName = "com.example.app",
                state = AppForwardingState(AppSourceMode.ENABLED, blocked = true),
            ),
        )
        assertTrue(
            AppNotificationIngressPolicy.shouldAccept(
                packageName = "com.example.app",
                state = AppForwardingState(AppSourceMode.ENABLED, blocked = false),
            ),
        )
    }
}
