package io.github.magisk317.forward.sender.config

import kotlinx.serialization.Serializable as KotlinSerializable


@KotlinSerializable
data class NtfySetting(
    var server: String = "",
    var topic: String = "",
    var token: String = "",
    var title: String = "",
    var priority: String = "3",
    var tags: String = "",
    // mTLS material, carried inline: see io.github.magisk317.forward.net.ClientTlsConfig.
    var clientCert: String = "",
    var clientCertPassword: String = "",
    var caCert: String = "",
)
