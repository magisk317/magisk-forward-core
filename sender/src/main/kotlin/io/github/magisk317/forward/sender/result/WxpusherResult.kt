package io.github.magisk317.forward.sender.result

import androidx.annotation.Keep
import kotlinx.serialization.Serializable as KotlinSerializable

@Keep
@KotlinSerializable
data class WxpusherResult(
    val code: Long = -1L,
    val msg: String = "",
)
