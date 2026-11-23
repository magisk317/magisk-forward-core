package io.github.magisk317.forward.sender.config

import kotlinx.serialization.Serializable as KotlinSerializable

@KotlinSerializable
data class QqBotSetting(
    var appId: String = "",
    val appSecret: String = "",
    var targetType: String = "group",
    var targetId: String = "",
    var msgType: String = "text",
    val titleTemplate: String = "",
)
