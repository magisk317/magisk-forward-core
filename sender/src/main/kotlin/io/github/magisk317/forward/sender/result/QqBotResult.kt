package io.github.magisk317.forward.sender.result

import androidx.annotation.Keep
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable as KotlinSerializable

@Keep
@KotlinSerializable
data class QqBotResult(
    @SerialName("access_token")
    val accessToken: String = "",
    @SerialName("expires_in")
    val expiresIn: Long = 0L,
    val code: Long = 0L,
    @SerialName("err_code")
    val errCode: Long = 0L,
    @SerialName("errcode")
    val errcode: Long = 0L,
    val message: String = "",
    @SerialName("msg")
    val msg: String = "",
    val id: String = "",
    val timestamp: String = "",
) {
    val effectiveErrorCode: Long
        get() = listOf(errCode, errcode, code).firstOrNull { it != 0L } ?: 0L

    val effectiveMessage: String
        get() = message.ifBlank { msg }
}
