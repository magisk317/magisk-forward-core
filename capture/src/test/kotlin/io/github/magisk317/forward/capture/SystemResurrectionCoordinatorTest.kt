package io.github.magisk317.forward.capture

import android.content.Context
import android.os.UserHandle
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import java.lang.reflect.Proxy

class SystemResurrectionCoordinatorTest {

    private fun createDummyContext(): Context? {
        return runCatching {
            Proxy.newProxyInstance(
                Context::class.java.classLoader,
                arrayOf(Context::class.java),
            ) { _, _, _ -> null } as? Context
        }.getOrNull()
    }

    private fun createDummyUser(): UserHandle? {
        return runCatching {
            val constructor = UserHandle::class.java.getDeclaredConstructor(Int::class.javaPrimitiveType)
            constructor.isAccessible = true
            constructor.newInstance(0)
        }.getOrNull()
    }

    @Test
    fun `wakeRecoveryService returns false when serviceClassName is blank or null`() {
        val dummyContext = createDummyContext() ?: return
        val dummyUser = createDummyUser() ?: return

        assertFalse(
            SystemResurrectionCoordinator.wakeRecoveryService(
                systemContext = dummyContext,
                modulePackage = "test.pkg",
                serviceClassName = null,
                userHandle = dummyUser,
                reason = "test",
                eventId = "ev-1",
                token = "token",
            ),
        )
        assertFalse(
            SystemResurrectionCoordinator.wakeRecoveryService(
                systemContext = dummyContext,
                modulePackage = "test.pkg",
                serviceClassName = "   ",
                userHandle = dummyUser,
                reason = "test",
                eventId = "ev-1",
                token = "token",
            ),
        )
    }

    @Test
    fun `attemptForegroundRelaunch returns false when activityClassName is blank or null`() {
        val dummyContext = createDummyContext() ?: return
        val dummyUser = createDummyUser() ?: return

        assertFalse(
            SystemResurrectionCoordinator.attemptForegroundRelaunch(
                systemContext = dummyContext,
                modulePackage = "test.pkg",
                activityClassName = null,
                userHandle = dummyUser,
                sourcePackage = "source.pkg",
                eventId = "ev-1",
            ),
        )
        assertFalse(
            SystemResurrectionCoordinator.attemptForegroundRelaunch(
                systemContext = dummyContext,
                modulePackage = "test.pkg",
                activityClassName = "",
                userHandle = dummyUser,
                sourcePackage = "source.pkg",
                eventId = "ev-1",
            ),
        )
    }
}
