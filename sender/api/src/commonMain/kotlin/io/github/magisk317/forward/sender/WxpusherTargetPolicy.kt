package io.github.magisk317.forward.sender

/** Validates and normalizes WxPusher recipient lists before a request is sent. */
object WxpusherTargetPolicy {
    /** Official WxPusher per-request caps; exceeding them is rejected with business code 1001. */
    const val MAX_UIDS = 2000
    const val MAX_TOPIC_IDS = 5
    const val MAX_SUMMARY_CHARS = 100

    /** Splits on ASCII and full-width list separators plus any whitespace, matching what users paste. */
    private val SEPARATORS = Regex("[,，;；\\s]+")

    fun csv(value: String): List<String> =
        value.split(SEPARATORS)
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinct()

    fun topicIds(value: String): List<Long> {
        val tokens = csv(value)
        require(tokens.all { it.toLongOrNull() != null }) {
            "WxPusher 主题 ID 必须是数字，并使用逗号（含全角）、分号或空白分隔"
        }
        return tokens.map(String::toLong).distinct()
    }

    fun requireWithinLimits(uidCount: Int, topicIdCount: Int) {
        require(uidCount <= MAX_UIDS) { "WxPusher 单次最多 $MAX_UIDS 个 UID" }
        require(topicIdCount <= MAX_TOPIC_IDS) { "WxPusher 单次最多 $MAX_TOPIC_IDS 个主题 ID" }
    }

    /** The API rejects the whole request when the summary is longer than 100 characters. */
    fun truncateSummary(value: String): String =
        if (value.length <= MAX_SUMMARY_CHARS) value else value.substring(0, MAX_SUMMARY_CHARS)
}
