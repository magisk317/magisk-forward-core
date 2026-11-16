package io.github.magisk317.forward.runtime.ingress

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ForwardReceiverPolicyDedupTest {
    private val appCopy = Copy(
        type = ForwardBroadcastContract.MSG_TYPE_APP_NOTIFY,
        source = ForwardBroadcastContract.SOURCE_NOTIFICATION_LISTENER,
        body = "Your verification code is 123456",
        channel = "bank-alerts",
    )
    private val smsCopy = appCopy.copy(
        type = ForwardBroadcastContract.MSG_TYPE_SMS,
        source = ForwardBroadcastContract.SOURCE_NMS_HOOK,
        body = "[Bank] Code: 123456. Do not share.",
        channel = null,
    )

    @Test
    fun `same type and mixed type code copies keep the first arrival through ten seconds`() {
        for ((first, second) in listOf(
            appCopy to appCopy,
            smsCopy to smsCopy,
            appCopy to smsCopy,
            smsCopy to appCopy,
        )) {
            for (gap in listOf(0L, 1L, 9_999L, 10_000L)) {
                val recent = mutableMapOf<String, Long>()
                val decisions = listOf(
                    drop(first, recent, 100_000L),
                    drop(second, recent, 100_000L + gap),
                )
                assertEquals(listOf(false, true), decisions, "${first.type} then ${second.type}, gap=$gap")
            }
        }
    }

    @Test
    fun `identical or mixed type copies beyond ten seconds both forward`() {
        for ((first, second) in listOf(
            appCopy to appCopy,
            smsCopy to smsCopy,
            appCopy to smsCopy,
            smsCopy to appCopy,
        )) {
            for (gap in listOf(10_001L, 20_000L, 60_000L)) {
                val recent = mutableMapOf<String, Long>()
                assertFalse(drop(first, recent, 100_000L))
                assertFalse(drop(second, recent, 100_000L + gap), "${first.type} then ${second.type}, gap=$gap")
            }
        }
    }

    @Test
    fun `dropped copies do not extend the window from the first accepted arrival`() {
        val recent = mutableMapOf<String, Long>()
        assertFalse(drop(appCopy, recent, 100_000L))
        assertTrue(drop(smsCopy, recent, 109_999L))
        assertFalse(drop(appCopy, recent, 110_001L))
        assertTrue(drop(smsCopy, recent, 110_002L))
    }

    @Test
    fun `different package sender or code remains independent across types`() {
        for (different in listOf(
            smsCopy.copy(packageName = "another.bank"),
            smsCopy.copy(sender = "Another bank"),
            smsCopy.copy(code = "654321"),
        )) {
            for ((first, second) in listOf(appCopy to different, different to appCopy)) {
                val recent = mutableMapOf<String, Long>()
                assertFalse(drop(first, recent, 100_000L))
                assertFalse(drop(second, recent, 100_001L), "Independent copy: $different")
            }
        }
    }

    @Test
    fun `code copies ignore body and channel differences within the same type`() {
        val recent = mutableMapOf<String, Long>()
        assertFalse(drop(appCopy, recent, 100_000L))
        assertTrue(drop(appCopy.copy(body = "123456", channel = "other-channel"), recent, 100_001L))
    }

    @Test
    fun `blank code app notifications retain package sender body and channel identity`() {
        for (blankCode in listOf(null, "", "  ")) {
            val first = appCopy.copy(code = blankCode)
            val recent = mutableMapOf<String, Long>()
            assertFalse(drop(first, recent, 100_000L))
            assertTrue(drop(first, recent, 110_000L))
            for (different in listOf(
                first.copy(packageName = "another.bank"),
                first.copy(sender = "Another bank"),
                first.copy(body = "A different notification"),
                first.copy(channel = "other-channel"),
            )) {
                assertFalse(drop(different, recent, 100_001L), "Independent blank-code notification: $different")
            }
            assertFalse(drop(first, recent, 110_001L))
        }
    }

    @Test
    fun `a missing code does not collapse into a code-bearing notification`() {
        for ((first, second) in listOf(
            appCopy to appCopy.copy(code = null),
            appCopy.copy(code = null) to appCopy,
        )) {
            val recent = mutableMapOf<String, Long>()
            assertFalse(drop(first, recent, 100_000L))
            assertFalse(drop(second, recent, 100_001L))
        }
    }

    private fun drop(copy: Copy, recent: MutableMap<String, Long>, now: Long): Boolean =
        ForwardReceiverPolicy.shouldDropDuplicateForward(
            msgType = copy.type,
            forwardSource = copy.source,
            packageName = copy.packageName,
            sender = copy.sender,
            body = copy.body,
            notifyChannelId = copy.channel,
            smsCode = copy.code,
            recentNotify = recent,
            nowMs = now,
        )

    private data class Copy(
        val type: String,
        val source: String,
        val packageName: String = "example.bank",
        val sender: String = "Bank",
        val code: String? = "123456",
        val body: String,
        val channel: String?,
    )
}
