package io.github.magisk317.forward.sender

/** Shared Server酱 key routing and validation used by both send and enable gates. */
object ServerchanKeyPolicy {
    private val maxPattern = Regex("^scx-([1-9][0-9]{0,19})-(.+)$")
    private val sctpPattern = Regex("^sctp(\\d+)t.+$", RegexOption.IGNORE_CASE)

    fun buildRequestUrl(rawSendKey: String): String {
        val sendKey = rawSendKey.trim()
        require(sendKey.isNotEmpty()) { "Server酱 SendKey 不能为空" }

        if (sendKey.startsWith("scx-")) {
            val match = maxPattern.matchEntire(sendKey)
                ?: throw IllegalArgumentException("Server酱 Max SendKey 格式无效")
            return "https://${match.groupValues[1]}.max.ft07.com/$sendKey.send"
        }

        if (sendKey.startsWith("sctp", ignoreCase = true)) {
            val match = sctpPattern.matchEntire(sendKey)
                ?: throw IllegalArgumentException("Server酱³ SendKey 格式无效")
            return "https://${match.groupValues[1]}.push.ft07.com/send/$sendKey.send"
        }

        return "https://sctapi.ftqq.com/$sendKey.send"
    }

    fun redactRequestUrl(url: String): String {
        val marker = ".send"
        val end = url.indexOf(marker)
        if (end < 0) return url
        val slash = url.lastIndexOf('/', end)
        if (slash < 0) return url
        return url.substring(0, slash + 1) + "***" + url.substring(end)
    }
}
