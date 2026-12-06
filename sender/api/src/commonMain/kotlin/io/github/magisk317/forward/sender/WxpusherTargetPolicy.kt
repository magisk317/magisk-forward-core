package io.github.magisk317.forward.sender

/** Validates and normalizes WxPusher recipient lists before a request is sent. */
object WxpusherTargetPolicy {
    fun csv(value: String): List<String> =
        value.split(',', '\n', ';').map(String::trim).filter(String::isNotEmpty)

    fun topicIds(value: String): List<Long> {
        val tokens = csv(value)
        require(tokens.all { it.toLongOrNull() != null }) {
            "WxPusher 主题 ID 必须是数字，并使用逗号、分号或换行分隔"
        }
        return tokens.map(String::toLong)
    }
}
