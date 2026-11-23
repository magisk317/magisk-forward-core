package io.github.magisk317.forward.engine.pipeline

import io.github.magisk317.forward.contract.constant.EventOrigin
import io.github.magisk317.forward.contract.constant.MessageType
import io.github.magisk317.forward.contract.constant.SenderSubscription
import io.github.magisk317.forward.contract.model.SenderActiveSchedule
import io.github.magisk317.forward.contract.model.SenderActiveScheduleEvaluator
import io.github.magisk317.forward.engine.event.RelayEvent
import io.github.magisk317.forward.engine.model.SenderIdentity
import kotlinx.datetime.LocalDateTime

object SenderSelectionPolicy {

    fun <T : SenderIdentity> scopeSenders(
        enabledSenders: List<T>,
        event: RelayEvent,
    ): List<T> {
        val targetIds = event.targetSenderIds
        if (event.origin == EventOrigin.INTERNAL) {
            return enabledSenders.filter { it.id in targetIds.orEmpty() }
        }
        return targetIds
            ?.takeIf { it.isNotEmpty() }
            ?.let { ids -> enabledSenders.filter { it.id in ids } }
            ?: enabledSenders
    }

    fun isAllowed(
        origin: EventOrigin,
        subscriptions: Set<SenderSubscription>,
        activeSchedule: SenderActiveSchedule,
        messageType: MessageType,
        now: LocalDateTime,
    ): Boolean {
        if (origin == EventOrigin.INTERNAL) return true
        return subscriptionFor(messageType) in subscriptions &&
            SenderActiveScheduleEvaluator.isAllowed(activeSchedule, messageType, now)
    }

    fun subscriptionFor(messageType: MessageType): SenderSubscription = when (messageType) {
        MessageType.SMS_CODE -> SenderSubscription.SMS_CODE
        MessageType.SMS_PLAIN -> SenderSubscription.SMS_PLAIN
        MessageType.APP_NOTIFY -> SenderSubscription.APP_NOTIFY
        MessageType.CALL_NOTIFY -> SenderSubscription.CALL_NOTIFY
    }
}
