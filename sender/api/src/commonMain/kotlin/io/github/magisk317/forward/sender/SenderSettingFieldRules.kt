package io.github.magisk317.forward.sender
import io.github.magisk317.forward.sender.config.BarkSetting
import io.github.magisk317.forward.sender.config.DingtalkGroupRobotSetting
import io.github.magisk317.forward.sender.config.DingtalkInnerRobotSetting
import io.github.magisk317.forward.sender.config.EmailSetting
import io.github.magisk317.forward.sender.config.FeishuAppSetting
import io.github.magisk317.forward.sender.config.FeishuSetting
import io.github.magisk317.forward.sender.config.GotifySetting
import io.github.magisk317.forward.sender.config.MatrixSetting
import io.github.magisk317.forward.sender.config.NtfySetting
import io.github.magisk317.forward.sender.config.PushdeerSetting
import io.github.magisk317.forward.sender.config.PushplusSetting
import io.github.magisk317.forward.sender.config.ServerchanSetting
import io.github.magisk317.forward.sender.config.SmsSetting
import io.github.magisk317.forward.sender.config.SocketSetting
import io.github.magisk317.forward.sender.config.TelegramSetting
import io.github.magisk317.forward.sender.config.UrlSchemeSetting
import io.github.magisk317.forward.sender.config.WebhookSetting
import io.github.magisk317.forward.sender.config.WeworkAgentSetting
import io.github.magisk317.forward.sender.config.WeworkRobotSetting
import io.github.magisk317.forward.sender.config.YunhuSetting
import io.github.magisk317.forward.engine.sender.SenderType
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import io.github.magisk317.forward.contract.model.ProxyType

/**
 * Field-level coercion and format predicates used by the sender setting
 * sanitizer and its repair subsystem.
 */
internal object SenderSettingFieldRules {
    private const val TELEGRAM_BOT_ID_MIN_LENGTH = 5
    private const val TELEGRAM_BOT_SECRET_MIN_LENGTH = 20
    fun safeString(any: Any?): String {
        return when (any) {
            null -> ""
            is String -> any
            is Map<*, *>, is Iterable<*>, is Array<*> -> ""
            else -> any.toString()
        }
    }

    fun safeMapStringString(any: Any?): Map<String, String> {
        if (any !is Map<*, *>) return emptyMap()
        val result = LinkedHashMap<String, String>()
        any.forEach { (key, value) ->
            val safeKey = safeString(key).trim()
            if (safeKey.isEmpty()) return@forEach
            result[safeKey] = safeString(value)
        }
        return result
    }

    fun safeEmailRecipients(any: Any?): MutableMap<String, Pair<String, String>> {
        if (any !is Map<*, *>) return mutableMapOf()
        val result = LinkedHashMap<String, Pair<String, String>>()
        any.forEach { (key, value) ->
            val email = safeString(key).trim()
            if (email.isEmpty()) return@forEach
            result[email] = safePairStringString(value)
        }
        return result.toMutableMap()
    }

    fun safeProxyType(any: Any?): ProxyType {
        return when (any) {
            is ProxyType -> any
            is String -> {
                runCatching { ProxyType.valueOf(any.trim().uppercase()) }
                    .getOrDefault(ProxyType.DIRECT)
            }
            else -> ProxyType.DIRECT
        }
    }

    internal fun safePairStringString(any: Any?): Pair<String, String> {
        return when (any) {
            is Pair<*, *> -> safeString(any.first) to safeString(any.second)
            is List<*> -> safeString(any.getOrNull(0)) to safeString(any.getOrNull(1))
            is Array<*> -> safeString(any.getOrNull(0)) to safeString(any.getOrNull(1))
            is Map<*, *> -> safeString(any["first"]) to safeString(any["second"])
            is String -> any to ""
            else -> "" to ""
        }
    }

    internal fun safeBoolean(any: Any?, defaultValue: Boolean): Boolean {
        return when (any) {
            null -> defaultValue
            is Boolean -> any
            is Number -> any.toInt() != 0
            is String -> when (any.trim().lowercase()) {
                "1", "true", "yes", "y", "on" -> true
                "0", "false", "no", "n", "off" -> false
                else -> defaultValue
            }
            else -> defaultValue
        }
    }

    internal fun safeInt(any: Any?, defaultValue: Int): Int {
        return when (any) {
            null -> defaultValue
            is Number -> any.toInt()
            is Boolean -> if (any) 1 else 0
            is String -> any.trim().toIntOrNull() ?: defaultValue
            else -> defaultValue
        }
    }


    internal fun isHttpMethod(value: Any?): Boolean {
        return safeString(value).trim().uppercase() in setOf("GET", "POST", "PUT", "PATCH")
    }

    internal fun isSocketMethod(value: Any?): Boolean {
        return safeString(value).trim().uppercase() in setOf("TCP", "UDP", "MQTT")
    }

    internal fun isMessageType(value: Any?): Boolean {
        return safeString(value).trim() in setOf("text", "markdown", "interactive", "sampleText", "sampleMarkdown")
    }

    internal fun isPushdeerType(value: Any?): Boolean {
        return safeString(value).trim() in setOf("text", "markdown")
    }

    internal fun isMatrixRoomId(value: Any?): Boolean {
        val text = safeString(value).trim()
        if (text.length < 3 || text.any { it.isWhitespace() }) return false
        return text.startsWith("!") || text.startsWith("#")
    }

    internal fun isUrlLike(value: Any?): Boolean {
        val text = safeString(value).trim()
        return text.startsWith("https://", ignoreCase = true) ||
            text.startsWith("http://", ignoreCase = true) ||
            text.startsWith("bark://", ignoreCase = true)
    }

    internal fun isHostLike(value: Any?): Boolean {
        val text = safeString(value).trim()
        if (text.isBlank() || text.any { it.isWhitespace() }) return false
        if (isUrlLike(text)) return true
        return '.' in text && !text.startsWith(".") && !text.endsWith(".")
    }

    internal fun isEmailLike(value: Any?): Boolean {
        val text = safeString(value).trim()
        val atIndex = text.indexOf('@')
        return atIndex > 0 && atIndex < text.lastIndex && '.' in text.substring(atIndex + 1)
    }

    internal fun isPortLike(value: Any?): Boolean {
        val port = safeString(value).trim().toIntOrNull() ?: return value is Number
        return port in 1..65535
    }

    internal fun isBooleanLike(value: Any?): Boolean {
        return when (value) {
            is Boolean -> true
            is Number -> value.toInt() == 0 || value.toInt() == 1
            is String -> normalized(value) in setOf("1", "0", "true", "false", "yes", "no", "y", "n", "on", "off")
            else -> false
        }
    }

    internal fun isTelegramBotToken(value: Any?): Boolean {
        val text = safeString(value).trim()
        val split = text.split(':', limit = 2)
        if (split.size != 2) return false
        return split[0].all { it.isDigit() } &&
            split[0].length >= TELEGRAM_BOT_ID_MIN_LENGTH &&
            split[1].length >= TELEGRAM_BOT_SECRET_MIN_LENGTH
    }

    internal fun isTelegramChatId(value: Any?): Boolean {
        val text = safeString(value).trim()
        return text.startsWith("@") && text.length > 1 ||
            text.toLongOrNull() != null
    }

    internal fun isTelegramThreadId(value: Any?): Boolean {
        val text = safeString(value).trim()
        return text.isBlank() || text.toLongOrNull() != null
    }

    internal fun isLikelyToken(value: Any?): Boolean {
        val text = safeString(value).trim()
        if (text.length < 6 || text.any { it.isWhitespace() }) return false
        return !isUrlLike(text) &&
            !isHttpMethod(text) &&
            !isSocketMethod(text) &&
            !isMessageType(text) &&
            !text.startsWith("{") &&
            !text.startsWith("[")
    }

    internal fun isLikelySecret(value: Any?): Boolean {
        return isLikelyToken(value) && !isTelegramChatId(value)
    }

    internal fun normalized(value: Any?): String = safeString(value).trim().lowercase()


    internal fun resolveValue(primary: Any?, rawJson: JsonObject?, vararg names: String): Any? {
        return primary ?: fieldValue(rawJson, *names)
    }

    internal fun resolveMatrixAccessToken(raw: MatrixSetting?, rawJson: JsonObject?): String {
        val accessToken = raw?.legacyAccessToken()
        if (accessToken != null) return accessToken
        return SenderSettingFieldRules.safeString(fieldValue(rawJson, "accessToken"))
    }

    internal fun fieldValue(rawJson: JsonObject?, vararg names: String): Any? {
        val element = firstFieldElement(rawJson, *names) ?: return null
        return jsonElementToAny(element)
    }

    internal fun firstFieldElement(rawJson: JsonObject?, vararg names: String): JsonElement? {
        if (rawJson == null) return null
        names.forEach { name ->
            val element = rawJson[name] ?: return@forEach
            if (element is JsonNull) return@forEach
            return element
        }
        return null
    }

    internal fun jsonElementToAny(element: JsonElement): Any? {
        return when (element) {
            JsonNull -> null
            is JsonPrimitive -> when {
                element.isString -> element.content
                element.booleanOrNull != null -> element.booleanOrNull
                element.intOrNull != null -> element.intOrNull
                element.longOrNull != null -> element.longOrNull
                element.doubleOrNull != null -> element.doubleOrNull
                else -> element.content
            }
            is JsonArray -> element.map { child -> jsonElementToAny(child) }
            is JsonObject -> buildMap {
                element.forEach { (key, value) ->
                    put(key, jsonElementToAny(value))
                }
            }
        }
    }

    // Sanctioned legacy bridge: the deprecated accessToken stays readable for
    // plaintext-fallback configs and crypto-state queries (see MatrixSetting).
    @Suppress("DEPRECATION")
    internal fun MatrixSetting.legacyAccessToken(): String = accessToken

    internal fun <T> parseSetting(json: String, serializer: KSerializer<T>): T? {
        return SenderSettingJson.decodeOrNull(serializer, json)
    }

}
