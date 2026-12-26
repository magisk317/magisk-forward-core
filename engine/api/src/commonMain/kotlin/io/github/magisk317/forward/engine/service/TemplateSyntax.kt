package io.github.magisk317.forward.engine.service

/**
 * Shared template syntax and title semantics for the body and sender pipelines.
 *
 * Both pipelines historically carried their own copy of the time pattern and title
 * fallback. Keeping them here makes the contract explicit without changing either
 * pipeline's supported syntax: body templates stay brace-only, sender templates keep
 * the lowercase-brace and legacy bracket forms.
 *
 * Tag forms:
 * - `{{NAME}}` plain tags (plus lowercase aliases and legacy `[snake_case]` on the
 *   sender pipeline).
 * - `{{NAME###pattern===replacement}}` regex tags: the pattern runs against the
 *   raw variable value and the replacement may reference capture groups (`$0`,
 *   `$1`, ...). A pattern that never matches keeps the whole raw value; an
 *   invalid pattern keeps the tag text. The separators are deliberately identical
 *   to the SmsForwarder tag syntax so migrated templates keep working.
 *
 * [renderTags] resolves every occurrence in a single pass against the raw value
 * map, so tag-shaped text inside a substituted value is never re-expanded.
 */
object TemplateSyntax {
    const val TIME_PATTERN: String = "yyyy.MM.dd HH:mm:ss"

    const val REGEX_TAG_SEPARATOR: String = "###"
    const val REGEX_REPLACEMENT_SEPARATOR: String = "==="

    // One pass over the raw template: the alternation carries the whole tag
    // grammar (brace tag with an optional regex part; legacy bracket names are
    // lowercase-only), so a token merely shaped like a tag can never leak into
    // the wrong branch and substituted values are never re-scanned.
    private val TAG_TOKEN = Regex(
        "\\{\\{([A-Za-z_][A-Za-z0-9_]*)(?:###(.*?)===([\\s\\S]*?))?\\}\\}|\\[([a-z][a-z0-9_]*)]",
    )

    // A literal backslash-n inside a replacement means a newline, mirroring the
    // SmsForwarder rule-level regexReplace semantics.
    private val LITERAL_NEWLINE_ESCAPE = Regex("\\\\n")

    private const val MAX_GROUP_DIGITS = 2

    /**
     * Renders brace tags in one pass. Bracket tags in [raw] stay inert: the body
     * pipeline historically supports brace tags only and keeps that contract.
     */
    fun renderTags(
        raw: String,
        values: Map<String, String>,
        includeLowercase: Boolean = false,
        valueTransform: (String) -> String = { it },
    ): String = TAG_TOKEN.replace(raw) { match ->
        if (match.groups[4] != null) {
            match.value
        } else {
            renderBraceTag(
                name = match.groupValues[1],
                pattern = match.groups[2]?.value,
                replacement = match.groups[3]?.value,
                values = values,
                includeLowercase = includeLowercase,
                valueTransform = valueTransform,
                tagText = match.value,
            )
        }
    }

    /**
     * Renders brace tags and legacy bracket tags in the same pass from separate
     * value maps; a value filled through one form is never picked up by the
     * other form.
     */
    fun renderTags(
        raw: String,
        braceValues: Map<String, String>,
        bracketValues: Map<String, String>,
        includeLowercase: Boolean = false,
        valueTransform: (String) -> String = { it },
    ): String = TAG_TOKEN.replace(raw) { match ->
        val bracketName = match.groups[4]?.value
        if (bracketName != null) {
            val value = bracketValues[bracketName] ?: return@replace match.value
            valueTransform(value)
        } else {
            renderBraceTag(
                name = match.groupValues[1],
                pattern = match.groups[2]?.value,
                replacement = match.groups[3]?.value,
                values = braceValues,
                includeLowercase = includeLowercase,
                valueTransform = valueTransform,
                tagText = match.value,
            )
        }
    }

    /**
     * Applies rule-style `pattern===replacement` post-processing lines to fully
     * rendered text, top to bottom. A line whose pattern fails to compile is
     * skipped while the remaining lines still apply. A line without the `===`
     * separator acts as a delete: the whole line is the pattern and the
     * replacement is empty, mirroring SmsForwarder's line semantics.
     */
    fun applyLineRegexes(text: String, spec: String): String {
        if (spec.isBlank()) {
            return text
        }
        var result = text
        spec.lineSequence().forEach { line ->
            if (line.isBlank()) {
                return@forEach
            }
            val sep = line.indexOf(REGEX_REPLACEMENT_SEPARATOR)
            val pattern = if (sep >= 0) line.substring(0, sep) else line
            val replacement =
                if (sep >= 0) line.substring(sep + REGEX_REPLACEMENT_SEPARATOR.length) else ""
            val regex = pattern.takeIf { it.isNotEmpty() }
                ?.let { runCatching { Regex(it) }.getOrNull() }
                ?: return@forEach
            val expanded = replacement.replace(LITERAL_NEWLINE_ESCAPE, "\n")
            result = regex.replace(result) { match -> expandGroups(expanded, match) }
        }
        return result
    }

    private fun renderBraceTag(
        name: String,
        pattern: String?,
        replacement: String?,
        values: Map<String, String>,
        includeLowercase: Boolean,
        valueTransform: (String) -> String,
        tagText: String,
    ): String {
        val rawValue = lookupValue(name, values, includeLowercase) ?: return tagText
        if (pattern == null) {
            return valueTransform(rawValue)
        }
        val regex = pattern.takeIf { it.isNotEmpty() }
            ?.let { runCatching { Regex(it) }.getOrNull() }
            ?: return tagText
        val expanded = replacement.orEmpty().replace(LITERAL_NEWLINE_ESCAPE, "\n")
        return valueTransform(
            regex.replace(rawValue) { match -> expandGroups(expanded, match) },
        )
    }

    private fun lookupValue(
        name: String,
        values: Map<String, String>,
        includeLowercase: Boolean,
    ): String? = values[name]
        ?: values.entries.firstOrNull { (key, _) ->
            includeLowercase && key.lowercase() == name.lowercase()
        }?.value

    /**
     * Expands `$0`-`$99` capture-group references (longest valid numeric prefix
     * wins, mirroring java.util.regex), `\x` quoting and a lone `$` as literal.
     * Implemented here so every KMP target shares one deterministic expansion
     * instead of per-platform replacement-string dialects.
     */
    private fun expandGroups(replacement: String, match: MatchResult): String {
        val out = StringBuilder(replacement.length)
        var i = 0
        while (i < replacement.length) {
            i = expandAt(replacement, i, match, out)
        }
        return out.toString()
    }

    private fun expandAt(
        replacement: String,
        i: Int,
        match: MatchResult,
        out: StringBuilder,
    ): Int {
        val c = replacement[i]
        if (c == '\\' && i + 1 < replacement.length) {
            out.append(replacement[i + 1])
            return i + 2
        }
        if (c != '$') {
            out.append(c)
            return i + 1
        }
        return expandGroupRef(replacement, i, match, out)
    }

    private fun expandGroupRef(
        replacement: String,
        i: Int,
        match: MatchResult,
        out: StringBuilder,
    ): Int {
        var digits = 0
        while (digits < MAX_GROUP_DIGITS &&
            i + 1 + digits < replacement.length &&
            replacement[i + 1 + digits] in '0'..'9'
        ) {
            digits++
        }
        val groupCount = match.groupValues.size
        while (digits > 0) {
            val index = replacement.substring(i + 1, i + 1 + digits).toInt()
            if (index < groupCount) {
                out.append(match.groupValues[index])
                return i + 1 + digits
            }
            digits--
        }
        out.append('$')
        return i + 1
    }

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
