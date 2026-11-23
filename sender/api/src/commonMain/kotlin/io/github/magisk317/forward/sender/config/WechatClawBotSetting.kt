package io.github.magisk317.forward.sender.config

import kotlinx.serialization.Serializable as KotlinSerializable

@KotlinSerializable
data class WechatClawBotSetting(
    var botToken: String = "",
    var ilinkUserId: String = "",
    var apiBaseUrl: String = "https://ilinkai.weixin.qq.com",
    val titleTemplate: String = "",
)
