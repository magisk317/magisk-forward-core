package io.github.magisk317.forward.sender

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class ChannelContentTransformTest {
    @Test
    fun lookaheadAndEqualsInsideRegex_areParsedAtFirstDelimiter() {
        assertEquals("OTP:123456", ChannelContentTransform.apply("code=123456", "code=(\\d+)===OTP:\$1"))
    }

    @Test
    fun multipleRules_applyInOrder() {
        assertEquals("OTP 654321", ChannelContentTransform.apply("code 123456", "code===OTP\n123456===654321"))
    }

    @Test
    fun wxpusherTopicIds_rejectInvalidTokens() {
        assertEquals(listOf(1L, 2L), WxpusherTargetPolicy.topicIds("1, 2"))
        assertThrows(IllegalArgumentException::class.java) {
            WxpusherTargetPolicy.topicIds("1,not-a-number")
        }
    }

    @Test
    fun wxpusherTopicIds_splitFullWidthAndDeduplicate() {
        assertEquals(listOf(1L, 2L), WxpusherTargetPolicy.topicIds("1；2，1"))
    }

    @Test
    fun wxpusherCsv_splitsFullWidthAndWhitespaceAndDeduplicates() {
        assertEquals(
            listOf("UID_a", "UID_b"),
            WxpusherTargetPolicy.csv("UID_a，UID_b；UID_a\n UID_b \t UID_a"),
        )
    }

    @Test
    fun wxpusherLimits_rejectOversizedRecipientLists() {
        assertThrows(IllegalArgumentException::class.java) {
            WxpusherTargetPolicy.requireWithinLimits(uidCount = WxpusherTargetPolicy.MAX_UIDS + 1, topicIdCount = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            WxpusherTargetPolicy.requireWithinLimits(uidCount = 0, topicIdCount = WxpusherTargetPolicy.MAX_TOPIC_IDS + 1)
        }
        WxpusherTargetPolicy.requireWithinLimits(
            uidCount = WxpusherTargetPolicy.MAX_UIDS,
            topicIdCount = WxpusherTargetPolicy.MAX_TOPIC_IDS,
        )
    }

    @Test
    fun wxpusherSummary_isTruncatedToApiLimit() {
        assertEquals(
            WxpusherTargetPolicy.MAX_SUMMARY_CHARS,
            WxpusherTargetPolicy.truncateSummary("摘".repeat(WxpusherTargetPolicy.MAX_SUMMARY_CHARS + 50)).length,
        )
        assertEquals("短摘要", WxpusherTargetPolicy.truncateSummary("短摘要"))
    }

    @Test
    fun emptyAndWhitespaceRules_areIgnored() {
        assertEquals("code 123456", ChannelContentTransform.apply("code 123456", "\n  \n"))
    }

    @Test
    fun malformedRule_isRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            ChannelContentTransform.apply("code", "\\d+")
        }
    }
}
