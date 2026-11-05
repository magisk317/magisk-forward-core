package io.github.magisk317.forward.sender

import io.github.magisk317.xposed.logging.DefaultLogSanitizer
import io.github.magisk317.xposed.logging.MagiskLogPolicy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SenderLoggerTest {

    @BeforeEach
    fun setUp() {
        MagiskLogPolicy.install(isDiagnosticBuild = true)
    }

    @AfterEach
    fun tearDown() {
        SenderLogger.resetForTest()
        MagiskLogPolicy.install(isDiagnosticBuild = false)
    }

    @Test
    fun senderLoggerKeepsBoundedPlaintextInDiagnosticBuilds() {
        var captured: CapturedSenderLog? = null
        SenderLogger.install(
            sink = object : SenderLogSink {
                override fun append(priority: Int, tag: String, message: String, force: Boolean, route: String?) {
                    captured = CapturedSenderLog(priority, tag, message, force, route)
                }
            },
        )

        SenderLogger.e("sender", "token=secret123 body=验证码123456")

        assertEquals(6, captured?.priority)
        assertEquals("sender", captured?.tag)
        assertEquals(SenderLogSink.ROUTE_SENDER, captured?.route)
        assertTrue(captured?.force ?: false)
        assertTrue(captured?.message.orEmpty().contains("secret123"))
        assertTrue(captured?.message.orEmpty().contains("验证码123456"))
        assertTrue(captured?.message.orEmpty().length <= DefaultLogSanitizer.LOG_MAX_LENGTH)
    }

    @Test
    fun senderLoggerDoesNotForceDebugRuntimeStorage() {
        var captured: CapturedSenderLog? = null
        SenderLogger.install(
            sink = object : SenderLogSink {
                override fun append(priority: Int, tag: String, message: String, force: Boolean, route: String?) {
                    captured = CapturedSenderLog(priority, tag, message, force, route)
                }
            },
        )

        SenderLogger.d("sender", "debug body=hello")

        assertEquals(3, captured?.priority)
        assertFalse(captured?.force ?: true)
    }

    @Test
    fun releasePolicyDropsSenderLogs() {
        var sinkCalls = 0
        SenderLogger.install(
            sink = object : SenderLogSink {
                override fun append(priority: Int, tag: String, message: String, force: Boolean, route: String?) {
                    sinkCalls += 1
                }
            },
        )
        MagiskLogPolicy.install(isDiagnosticBuild = false)

        SenderLogger.e("sender", "body=plaintext")

        assertEquals(0, sinkCalls)
    }

    private data class CapturedSenderLog(
        val priority: Int,
        val tag: String,
        val message: String,
        val force: Boolean,
        val route: String?,
    )
}
