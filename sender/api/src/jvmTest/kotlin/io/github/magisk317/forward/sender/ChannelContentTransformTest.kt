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
