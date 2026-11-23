package io.github.magisk317.forward.contract.constant

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class SenderSubscription(val bitMask: Int) {
    @SerialName("sms_code")
    SMS_CODE(1 shl 0),

    @SerialName("sms_plain")
    SMS_PLAIN(1 shl 1),

    @SerialName("app_notify")
    APP_NOTIFY(1 shl 2),

    @SerialName("call_notify")
    CALL_NOTIFY(1 shl 3),
    ;

    companion object {
        fun fromMask(mask: Int): Set<SenderSubscription> =
            entries.filterTo(linkedSetOf()) { mask and it.bitMask != 0 }

        fun maskOf(subscriptions: Iterable<SenderSubscription>): Int =
            subscriptions.fold(0) { mask, subscription -> mask or subscription.bitMask }
    }
}
