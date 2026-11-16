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
}
