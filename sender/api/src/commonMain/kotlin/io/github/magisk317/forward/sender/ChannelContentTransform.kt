package io.github.magisk317.forward.sender

/** Applies sender-local regex rules after the shared message template has rendered. */
object ChannelContentTransform {
    fun apply(content: String, rules: String): String {
        var transformed = content
        parse(rules).forEach { rule ->
            transformed = rule.regex.replace(transformed, rule.replacement)
        }
        return transformed
    }

    fun parse(rules: String): List<Rule> {
        return rules.lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .map { line ->
                val delimiter = line.indexOf("===")
                require(delimiter > 0) { "通道正则必须使用 regex===replacement 格式" }
                val expression = line.substring(0, delimiter)
                val replacement = line.substring(delimiter + 3)
                Rule(Regex(expression), replacement)
            }
            .toList()
    }

    data class Rule(
        val regex: Regex,
        val replacement: String,
    )
}
