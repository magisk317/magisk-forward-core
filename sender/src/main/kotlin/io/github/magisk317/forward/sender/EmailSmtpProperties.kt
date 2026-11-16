package io.github.magisk317.forward.sender

import java.util.Properties

internal object EmailSmtpProperties {
    const val CONNECTION_TIMEOUT_MS = 10_000
    const val READ_TIMEOUT_MS = 30_000
    const val WRITE_TIMEOUT_MS = 30_000

    fun create(host: String, port: String, ssl: Boolean, startTls: Boolean): Properties = Properties().apply {
        put("mail.smtp.host", host)
        put("mail.smtp.port", port)
        put("mail.smtp.auth", "true")
        put("mail.smtp.ssl.enable", ssl.toString())
        put("mail.smtp.starttls.enable", startTls.toString())
        put("mail.smtp.connectiontimeout", CONNECTION_TIMEOUT_MS.toString())
        put("mail.smtp.timeout", READ_TIMEOUT_MS.toString())
        put("mail.smtp.writetimeout", WRITE_TIMEOUT_MS.toString())
    }
}
