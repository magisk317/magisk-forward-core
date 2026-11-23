package io.github.magisk317.forward.sender.result

import androidx.annotation.Keep
import kotlinx.serialization.Serializable as KotlinSerializable

@Keep
@KotlinSerializable
data class QqBotResult(
    val accessToken: String = "",
    val expiresIn: String = "",
    val code: Long = 0L,
    val errCode: Long = 0L,
    val message: String = "",
    val id: String = "",
    val timestamp: String = "",
)
