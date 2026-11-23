package io.github.magisk317.forward.engine.event

import io.github.magisk317.forward.contract.constant.EventOrigin
import io.github.magisk317.forward.contract.constant.MessageType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RelayEventOriginTest {

    @Test
    fun originDefaultsToExternal() {
        val event = RelayEvent(
            messageType = MessageType.APP_NOTIFY,
            sourceType = "test",
            sender = "title",
            body = "body",
            timestamp = 1L,
            packageName = "com.example.app",
            notifyChannelId = "",
            companyOrAppName = "",
            smsCode = null,
            callType = 0,
            callStage = "",
            simSlot = 0,
            subId = 0,
        )

        assertEquals(EventOrigin.EXTERNAL, event.origin)
    }

    @Test
    fun batteryReminderFactoryMarksItsTargetedEventInternal() {
        val event = RelayEvent.batteryReminder(
            title = "Reminder",
            content = "Battery is low",
            timestamp = 1L,
            packageName = "com.example.app",
            senderId = 3L,
            sourceType = "battery",
        )

        assertEquals(EventOrigin.INTERNAL, event.origin)
    }
}
