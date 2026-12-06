package io.github.magisk317.forward.sender.config

import kotlinx.serialization.Serializable as KotlinSerializable
import io.github.magisk317.forward.contract.model.ProxyType


@KotlinSerializable
data class WebhookSetting(
    val method: String = "POST",
    var webServer: String = "",
    val secret: String = "",
    val response: String = "",
    val webParams: String = "",
    val headers: Map<String, String> = mapOf(),
    @KotlinSerializable(with = ProxyTypeSerializer::class)
    val proxyType: ProxyType = ProxyType.DIRECT,
    val proxyHost: String = "",
    val proxyPort: String = "",
    val proxyAuthenticator: Boolean = false,
    val proxyUsername: String = "",
    val proxyPassword: String = "",
    // mTLS material, carried inline: see io.github.magisk317.forward.net.ClientTlsConfig.
    val clientCert: String = "",
    val clientCertPassword: String = "",
    val caCert: String = "",
    val channelRegex: String = "",
) {
}
