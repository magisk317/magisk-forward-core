package io.github.magisk317.forward.sender

import io.github.magisk317.forward.engine.service.TemplateSyntax
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TemplateSyntaxTest {
    @Test
    fun renderBraces_replacesUppercaseOnlyByDefault() {
        assertEquals(
            "A/{{from}}",
            TemplateSyntax.renderBraces("{{FROM}}/{{from}}", mapOf("FROM" to "A")),
        )
    }

    @Test
    fun renderBraces_replacesLowercaseWhenEnabled() {
        assertEquals(
            "A/A",
            TemplateSyntax.renderBraces(
                raw = "{{FROM}}/{{from}}",
                values = mapOf("FROM" to "A"),
                includeLowercase = true,
            ),
        )
    }

    @Test
    fun renderBrackets_replacesLegacySnakeCase() {
        assertEquals(
            "123456",
            TemplateSyntax.renderBrackets("[sms_code]", mapOf("sms_code" to "123456")),
        )
    }

    @Test
    fun renderBraces_appliesValueTransformToBothCases() {
        assertEquals(
            "x-a/x-a",
            TemplateSyntax.renderBraces(
                raw = "{{FROM}}/{{from}}",
                values = mapOf("FROM" to "a"),
                includeLowercase = true,
                valueTransform = { "x-$it" },
            ),
        )
    }

    @Test
    fun resolveTitle_prefersTitleThenSourceThenSender() {
        assertEquals("own", TemplateSyntax.resolveTitle("own", "source", "sender"))
        assertEquals("source", TemplateSyntax.resolveTitle("", "source", "sender"))
        assertEquals("sender", TemplateSyntax.resolveTitle("", "", "sender"))
        assertEquals("sender", TemplateSyntax.resolveTitle("   ", "   ", "sender"))
    }

    @Test
    fun renderTags_extractsThroughRegexTag() {
        assertEquals(
            "工商银行",
            TemplateSyntax.renderTags(
                "{{SMS###.*【(.+?)】.*===$1}}",
                mapOf("SMS" to "【工商银行】验证码 123456"),
            ),
        )
    }

    @Test
    fun renderTags_resolvesTwoRegexTagsOfOneVariable() {
        // SmsForwarder PR #795 regression: matching stays on the raw value while
        // each resolved tag accumulates into the running result.
        assertEquals(
            "bank=工商银行 code=123456",
            TemplateSyntax.renderTags(
                "bank={{SMS###.*【(.+?)】.*===$1}} code={{SMS###.*?(\\d{4,8}).*===$1}}",
                mapOf("SMS" to "【工商银行】您的验证码为123456"),
            ),
        )
    }

    @Test
    fun renderTags_nonMatchingPatternKeepsWholeRawValue() {
        assertEquals(
            "plain",
            TemplateSyntax.renderTags("{{SMS###nomatch===$0}}", mapOf("SMS" to "plain")),
        )
    }

    @Test
    fun renderTags_invalidPatternKeepsTagText() {
        val raw = "{{SMS###(unbalanced===$1}}"
        assertEquals(raw, TemplateSyntax.renderTags(raw, mapOf("SMS" to "text")))
    }

    @Test
    fun renderTags_unknownNameKeepsTagText() {
        val raw = "{{NOPE###a===$0}}"
        assertEquals(raw, TemplateSyntax.renderTags(raw, mapOf("SMS" to "text")))
    }

    @Test
    fun renderTags_supportsLowercaseAliasForRegexTags() {
        assertEquals(
            "1234",
            TemplateSyntax.renderTags(
                "{{sms###验证码(\\d+)===$1}}",
                mapOf("SMS" to "验证码1234"),
                includeLowercase = true,
            ),
        )
    }

    @Test
    fun renderTags_appliesValueTransformAfterExtraction() {
        assertEquals(
            "<b>",
            TemplateSyntax.renderTags(
                "{{SMS###a(.)===$1}}",
                mapOf("SMS" to "ab"),
                valueTransform = { "<$it>" },
            ),
        )
    }

    @Test
    fun renderTags_neverExpandsTagShapedValueText() {
        val content = "hello {{SMS}} and {{SMS###x===y}} keep {CODE}"
        assertEquals(content, TemplateSyntax.renderTags("{{SMS}}", mapOf("SMS" to content)))
    }

    @Test
    fun renderTags_fallsBackToLongestValidGroupReference() {
        assertEquals(
            "a2",
            TemplateSyntax.renderTags("{{SMS###(a)(b)===$12}}", mapOf("SMS" to "ab")),
        )
    }

    @Test
    fun renderTags_expandsBackslashQuotingAndLoneDollar() {
        assertEquals(
            "-a-$$--",
            TemplateSyntax.renderTags("{{SMS###(a)===-$1-$$-\\-}}", mapOf("SMS" to "a")),
        )
    }

    @Test
    fun renderTags_keepsBracketTagsInertInSingleMapOverload() {
        assertEquals(
            "[sms_code] Y",
            TemplateSyntax.renderTags(
                "[sms_code] {{SMS}}",
                mapOf("sms_code" to "X", "SMS" to "Y"),
            ),
        )
    }

    @Test
    fun renderTags_combinedOverloadFillsBothTagForms() {
        assertEquals(
            "42/legacy 7",
            TemplateSyntax.renderTags(
                raw = "{{SMS###.*?(\\d+).*===$1}}/[sms_code]",
                braceValues = mapOf("SMS" to "code 42"),
                bracketValues = mapOf("sms_code" to "legacy 7"),
            ),
        )
    }

    @Test
    fun renderTags_turnsLiteralBackslashNIntoNewline() {
        assertEquals(
            "a\nXb\nX",
            TemplateSyntax.renderTags("{{SMS###[ab]===$0\\nX}}", mapOf("SMS" to "ab")),
        )
    }

    @Test
    fun applyLineRegexes_appliesLinesTopToBottom() {
        assertEquals(
            "A1\nB2\nc",
            TemplateSyntax.applyLineRegexes("a1\nb2\nc3", "a1===A1\nb2===B2\n3==="),
        )
    }

    @Test
    fun applyLineRegexes_skipsInvalidLineAndAppliesTheRest() {
        assertEquals(
            "kept",
            TemplateSyntax.applyLineRegexes("keep", "(bad===x\nkeep===kept"),
        )
    }

    @Test
    fun applyLineRegexes_turnsLiteralBackslashNIntoNewlineAndIgnoresBlankSpec() {
        assertEquals("x\ny", TemplateSyntax.applyLineRegexes("x-y", "-===\\n"))
        assertEquals("same", TemplateSyntax.applyLineRegexes("same", "   "))
    }

    @Test
    fun applyLineRegexes_supportsGroupReferences() {
        assertEquals("num-42", TemplateSyntax.applyLineRegexes("42", "(\\d+)===num-$1"))
    }

    @Test
    fun applyLineRegexes_lineWithoutSeparatorDeletesMatchesLikeSmsForwarder() {
        assertEquals("ac", TemplateSyntax.applyLineRegexes("abc", "b"))
    }

    @Test
    fun renderTags_treatsNonAsciiDigitAfterDollarAsLiteral() {
        // JVM Char.isDigit accepts non-ASCII decimal digits while String.toInt does not;
        // the scan must stay ASCII-only so every KMP target degrades identically.
        assertEquals(
            "\$١",
            TemplateSyntax.renderTags("{{SMS###(a)===\$١}}", mapOf("SMS" to "a")),
        )
    }
}
