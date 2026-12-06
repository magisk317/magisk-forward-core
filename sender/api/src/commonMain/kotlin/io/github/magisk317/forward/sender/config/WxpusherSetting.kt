package io.github.magisk317.forward.sender.config

import kotlinx.serialization.Serializable as KotlinSerializable

@KotlinSerializable
data class WxpusherSetting(
    var appToken: String = "",
    val uids: String = "",
    val topicIds: String = "",
    val spt: String = "",
    val contentType: String = "1",
    val summary: String = "",
    val titleTemplate: String = "",
    val channelRegex: String = "",
)
