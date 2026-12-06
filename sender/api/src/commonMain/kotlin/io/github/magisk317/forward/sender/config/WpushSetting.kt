package io.github.magisk317.forward.sender.config

import kotlinx.serialization.Serializable as KotlinSerializable

@KotlinSerializable
data class WpushSetting(
    var apiKey: String = "",
    val channel: String = "wechat",
    val topicCode: String = "",
    val titleTemplate: String = "",
)
