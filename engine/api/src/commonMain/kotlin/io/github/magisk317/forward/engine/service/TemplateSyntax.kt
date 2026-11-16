package io.github.magisk317.forward.engine.service

/**
 * Shared template syntax and title semantics for the body and sender pipelines.
 *
 * Both pipelines historically carried their own copy of the time pattern and title
 * fallback. Keeping them here makes the contract explicit without changing either
 * pipeline's supported syntax: body templates stay brace-only, sender templates keep
 * the lowercase-brace and legacy bracket forms.
 */
object TemplateSyntax {
    const val TIME_PATTERN: String = "yyyy.MM.dd HH:mm:ss"

    fun renderBraces(
        raw: String,
        values: Map<String, String>,
        includeLowercase: Boolean = false,
        valueTransform: (String) -> String = { it },
    ): String {
        var rendered = raw
        values.forEach { (name, value) ->
            val transformed = valueTransform(value)
            rendered = rendered.replace("{{$name}}", transformed)
            if (includeLowercase) {
                rendered = rendered.replace("{{${name.lowercase()}}}", transformed)
            }
        }
        return rendered
    }

    fun renderBrackets(
        raw: String,
        values: Map<String, String>,
        valueTransform: (String) -> String = { it },
    ): String {
        var rendered = raw
        values.forEach { (name, value) ->
            rendered = rendered.replace("[$name]", valueTransform(value))
        }
        return rendered
    }

    /** Effective title: own title, then source label, then sender. */
    fun resolveTitle(title: String, sourceLabel: String, sender: String): String =
        title.ifBlank { sourceLabel.ifBlank { sender } }
}
