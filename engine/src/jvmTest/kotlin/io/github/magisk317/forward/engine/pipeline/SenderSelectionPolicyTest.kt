package io.github.magisk317.forward.engine.pipeline

import io.github.magisk317.forward.contract.constant.EventOrigin
import io.github.magisk317.forward.contract.constant.MessageType
import io.github.magisk317.forward.contract.constant.SenderSubscription
import io.github.magisk317.forward.contract.model.SenderActiveSchedule
import io.github.magisk317.forward.contract.model.SenderActiveScheduleRange
import io.github.magisk317.forward.contract.model.SenderActiveScheduleRule
import io.github.magisk317.forward.engine.event.RelayEvent
import io.github.magisk317.forward.engine.model.SenderIdentity
import kotlinx.datetime.LocalDateTime
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SenderSelectionPolicyTest {

    private val now = LocalDateTime(2026, 11, 23, 12, 0)

    @Test
    fun externalEvents_requireCategorySubscriptionAndActiveSchedule() {
        assertFalse(
            SenderSelectionPolicy.isAllowed(
                EventOrigin.EXTERNAL,
                emptySet(),
                SenderActiveSchedule(),
                MessageType.SMS_CODE,
                now,
            ),
        )
        assertFalse(
            SenderSelectionPolicy.isAllowed(
                EventOrigin.EXTERNAL,
                setOf(SenderSubscription.SMS_CODE),
                SenderActiveSchedule(
                    sms = SenderActiveScheduleRule(
                        enabled = true,
                        mode = "whitelist",
                        ranges = listOf(SenderActiveScheduleRange("09:00", "10:00")),
                    ),
                ),
                MessageType.SMS_CODE,
                now,
            ),
        )
        assertTrue(
            SenderSelectionPolicy.isAllowed(
                EventOrigin.EXTERNAL,
                setOf(SenderSubscription.SMS_CODE),
                SenderActiveSchedule(),
                MessageType.SMS_CODE,
                now,
            ),
        )
    }

    @Test
    fun internalEvents_ignoreExternalCategoryAndSchedule() {
        assertTrue(
            SenderSelectionPolicy.isAllowed(
                EventOrigin.INTERNAL,
                emptySet(),
                SenderActiveSchedule(
                    sms = SenderActiveScheduleRule(
                        enabled = true,
                        mode = "whitelist",
                        ranges = listOf(SenderActiveScheduleRange("09:00", "10:00")),
                    ),
                ),
                MessageType.SMS_CODE,
                now,
            ),
        )
    }

    @Test
    fun internalEvents_areScopedToExplicitTargets() {
        val senders = listOf(TestSender(1L), TestSender(2L))
        val targeted = event(EventOrigin.INTERNAL, listOf(2L))
        val untargeted = event(EventOrigin.INTERNAL, null)

        assertTrue(SenderSelectionPolicy.scopeSenders(senders, targeted).map { it.id } == listOf(2L))
        assertTrue(SenderSelectionPolicy.scopeSenders(senders, untargeted).isEmpty())
    }

    private fun event(origin: EventOrigin, targetIds: List<Long>?): RelayEvent = RelayEvent(
        messageType = MessageType.APP_NOTIFY,
        sourceType = "test",
        sender = "",
        body = "",
        timestamp = 0L,
        packageName = "",
        notifyChannelId = "",
        companyOrAppName = "",
        smsCode = null,
        callType = 0,
        callStage = "",
        simSlot = 0,
        subId = 0,
        targetSenderIds = targetIds,
        origin = origin,
    )

    private data class TestSender(override val id: Long) : SenderIdentity
}
