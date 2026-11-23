package io.github.magisk317.forward.engine.model

import android.os.Parcelable
import io.github.magisk317.forward.contract.constant.SenderSubscription
import io.github.magisk317.forward.engine.sender.SenderActiveSchedule
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import java.util.Date

@Parcelize
@Serializable
data class Sender(
    override val id: Long = 0,
    var type: Int = 1,
    var name: String = "",
    var jsonSetting: String = "",
    var status: Int = 1,
    @Serializable(with = DateAsMillisSerializer::class)
    var time: Date = Date(),
    var subscriptions: Set<SenderSubscription> = setOf(
        SenderSubscription.SMS_CODE,
        SenderSubscription.SMS_PLAIN,
        SenderSubscription.APP_NOTIFY,
    ),
    var activeSchedule: SenderActiveSchedule = SenderActiveSchedule(),
    var priority: Int = 0,
    var customTemplate: String = "",
) : Parcelable, SenderIdentity
