package io.github.magisk317.forward.runtime.ingress

import android.content.Intent
import io.github.magisk317.forward.contract.ForwardBroadcastContract as WireContract
import io.github.magisk317.xposed.runtime.contract.sim.SmsRoutingIntentExtras

/**
 * Consumer-side read/write surface for forwarded broadcasts.
 *
 * The wire keys are single-sourced from the producer-side [WireContract] — one
 * IPC channel carries one key set, and the historical duplicate literals
 * (`EXTRA_MSG_TYPE` vs `EXTRA_MESSAGE_TYPE`, a second `buildEventId`) drifted
 * once already. Only the blacklist-hit extras live here: the blacklist hit
 * record is a consumer-side concept the producer never writes.
 */
object ForwardBroadcastContract {
    const val EXTRA_EVENT_ID = WireContract.EXTRA_EVENT_ID
    const val EXTRA_SENDER = WireContract.EXTRA_SENDER
    const val EXTRA_BODY = WireContract.EXTRA_BODY
    const val EXTRA_DATE = WireContract.EXTRA_DATE
    const val EXTRA_COMPANY = WireContract.EXTRA_COMPANY
    const val EXTRA_SMS_CODE = WireContract.EXTRA_SMS_CODE
    const val EXTRA_PACKAGE_NAME = WireContract.EXTRA_PACKAGE_NAME
    const val EXTRA_NOTIFY_CHANNEL_ID = WireContract.EXTRA_NOTIFY_CHANNEL_ID
    const val EXTRA_MSG_TYPE = WireContract.EXTRA_MESSAGE_TYPE
    const val EXTRA_FORWARD_SOURCE = WireContract.EXTRA_FORWARD_SOURCE
    const val EXTRA_CALL_STAGE = WireContract.EXTRA_CALL_STAGE
    const val EXTRA_CALL_TYPE = WireContract.EXTRA_CALL_TYPE
    const val EXTRA_IPC_TOKEN = WireContract.EXTRA_IPC_TOKEN
    const val EXTRA_SIM_SLOT = WireContract.EXTRA_SIM_SLOT
    const val EXTRA_SUB_ID = WireContract.EXTRA_SUB_ID
    const val EXTRA_APP_ICON = WireContract.EXTRA_APP_ICON
    const val EXTRA_MATCH_TYPE = "blacklist_match_type"
    const val EXTRA_PATTERN = "blacklist_pattern"
    const val EXTRA_ACTION_DELETE = "blacklist_action_delete"
    const val EXTRA_ACTION_BLOCK = "blacklist_action_block"
    const val EXTRA_BLOCK_REASON = "blacklist_block_reason"
    const val EXTRA_CREATED_AT = "blacklist_created_at"
    const val EXTRA_BLACKLIST_SOURCE = "blacklist_hit_source"

    const val MSG_TYPE_SMS = "sms"
    const val MSG_TYPE_APP_NOTIFY = "app_notify"
    const val MSG_TYPE_CALL_NOTIFY = "call_notify"
    const val MSG_TYPE_BLACKLIST_HIT = "blacklist_hit"

    const val SOURCE_SMS_HOOK = "sms_hook"
    const val SOURCE_NOTIFICATION_LISTENER = "nls"
    const val SOURCE_NMS_HOOK = "nms_hook"
    const val SOURCE_TELEPHONY_STATE = "telephony_state"

    fun populatePayload(
        intent: Intent,
        sender: String?,
        body: String?,
        date: Long,
        company: String?,
        smsCode: String?,
        packageName: String?,
        notifyChannelId: String,
        msgType: String,
        forwardSource: String,
        eventId: String,
        callType: Int? = null,
        callStage: String? = null,
        simSlot: Int? = null,
        subId: Int? = null,
        appIcon: String = "",
    ) {
        intent.putExtra(EXTRA_EVENT_ID, eventId)
        intent.putExtra(EXTRA_SENDER, sender)
        intent.putExtra(EXTRA_BODY, body)
        intent.putExtra(EXTRA_DATE, date)
        intent.putExtra(EXTRA_COMPANY, company)
        intent.putExtra(EXTRA_SMS_CODE, smsCode)
        intent.putExtra(EXTRA_PACKAGE_NAME, packageName)
        intent.putExtra(EXTRA_NOTIFY_CHANNEL_ID, notifyChannelId)
        intent.putExtra(EXTRA_MSG_TYPE, msgType)
        intent.putExtra(EXTRA_FORWARD_SOURCE, forwardSource)
        callType?.let { intent.putExtra(EXTRA_CALL_TYPE, it) }
        callStage?.let { intent.putExtra(EXTRA_CALL_STAGE, it) }
        simSlot?.let { intent.putExtra(EXTRA_SIM_SLOT, it) }
        subId?.let { intent.putExtra(EXTRA_SUB_ID, it) }
        if (appIcon.isNotEmpty()) intent.putExtra(EXTRA_APP_ICON, appIcon)
    }

    fun putIpcToken(intent: Intent, token: String?) {
        if (!token.isNullOrBlank()) {
            intent.putExtra(EXTRA_IPC_TOKEN, token)
        }
    }

    fun copySimRoutingExtras(source: Intent, target: Intent) {
        SmsRoutingIntentExtras.copyFrom(source, target)
    }

    fun readIntExtra(intent: Intent, vararg keys: String): Int? {
        return SmsRoutingIntentExtras.readIntExtra(intent, *keys)
    }

    fun buildEventId(prefix: String, seed: String): String =
        WireContract.buildEventId(prefix, seed)
}
