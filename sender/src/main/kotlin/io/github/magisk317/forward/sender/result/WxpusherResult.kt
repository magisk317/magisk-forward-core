package io.github.magisk317.forward.sender.result

import androidx.annotation.Keep
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.Serializable as KotlinSerializable

@Keep
@KotlinSerializable
data class WxpusherResult(
    val code: Long = -1L,
    val msg: String = "",
    // The standard endpoint answers with a per-target array while simple-push may answer with a
    // scalar, so the field stays untyped here and is narrowed by WxpusherUtils per mode.
    val data: JsonElement? = null,
)

/** Per-uid / per-topic task-creation outcome; a code other than 1000 means that target was not queued. */
@Keep
@KotlinSerializable
data class WxpusherDelivery(
    val uid: String? = null,
    val topicId: Long? = null,
    val code: Long = -1L,
    val status: String = "",
)
