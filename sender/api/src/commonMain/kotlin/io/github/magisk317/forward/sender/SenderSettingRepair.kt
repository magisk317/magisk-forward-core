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
 * Legacy-field repair subsystem for sanitized sender settings.
 */
internal object SenderSettingRepair {
    internal fun repairTelegramSetting(setting: TelegramSetting): TelegramSetting {
        val defaults = TelegramSetting()
        var method = setting.method
        var apiToken = setting.apiToken
        var chatId = setting.chatId
        var messageThreadId = setting.messageThreadId
        var movedToken = false

        if (!SenderSettingFieldRules.isHttpMethod(method) && SenderSettingFieldRules.isHttpMethod(apiToken)) {
            method = apiToken
            apiToken = ""
        }
        if (!SenderSettingFieldRules.isTelegramBotToken(apiToken) && SenderSettingFieldRules.isTelegramBotToken(chatId)) {
            apiToken = chatId
            chatId = ""
            movedToken = true
        }
        if (movedToken && !SenderSettingFieldRules.isTelegramChatId(chatId) && SenderSettingFieldRules.isTelegramChatId(messageThreadId)) {
            chatId = messageThreadId
            messageThreadId = ""
        }

        val repaired = repairFields(
            "apiBase" to setting.apiBase,
            "method" to method,
            "apiToken" to apiToken,
            "chatId" to chatId,
            "messageThreadId" to messageThreadId,
            "proxyType" to setting.proxyType,
            "proxyHost" to setting.proxyHost,
            "proxyPort" to setting.proxyPort,
            "proxyAuthenticator" to setting.proxyAuthenticator,
            "parseMode" to setting.parseMode,
        )
        return setting.copy(
            apiBase = repaired.string("apiBase").ifBlank { defaults.apiBase },
            method = repaired.enumString("method", defaults.method),
            apiToken = repaired.string("apiToken"),
            chatId = repaired.string("chatId"),
            messageThreadId = repaired.string("messageThreadId"),
            proxyType = repaired.proxy("proxyType"),
            proxyHost = repaired.string("proxyHost"),
            proxyPort = repaired.string("proxyPort"),
            proxyAuthenticator = repaired.boolean("proxyAuthenticator", defaults.proxyAuthenticator),
            parseMode = repaired.enumString("parseMode", defaults.parseMode),
        )
    }

    internal fun repairFeishuSetting(setting: FeishuSetting): FeishuSetting {
        val defaults = FeishuSetting()
        var webhook = setting.webhook
        var secret = setting.secret
        var msgType = setting.msgType

        if (!SenderSettingFieldRules.isUrlLike(webhook) && SenderSettingFieldRules.isUrlLike(secret)) {
            webhook = secret
            secret = ""
            if (SenderSettingFieldRules.isLikelySecret(msgType)) {
                secret = msgType
            }
            msgType = defaults.msgType
        }

        val repaired = repairFields(
            "webhook" to webhook,
            "secret" to secret,
            "msgType" to msgType,
        )
        return setting.copy(
            webhook = repaired.string("webhook"),
            secret = repaired.string("secret"),
            msgType = repaired.enumString("msgType", defaults.msgType),
        )
    }

    internal fun repairWebhookSetting(setting: WebhookSetting): WebhookSetting {
        val defaults = WebhookSetting()
        var method = setting.method
        var webServer = setting.webServer
        var secret = setting.secret
        var response = setting.response

        if (!SenderSettingFieldRules.isHttpMethod(method) && SenderSettingFieldRules.isHttpMethod(webServer)) {
            method = webServer
            webServer = ""
        }
        if (!SenderSettingFieldRules.isUrlLike(webServer) && SenderSettingFieldRules.isUrlLike(secret)) {
            webServer = secret
            secret = ""
            if (SenderSettingFieldRules.isLikelySecret(response)) {
                secret = response
                response = ""
            }
        }

        val repaired = repairFields(
            "method" to method,
            "webServer" to webServer,
            "secret" to secret,
            "response" to response,
            "proxyType" to setting.proxyType,
            "proxyHost" to setting.proxyHost,
            "proxyPort" to setting.proxyPort,
            "proxyAuthenticator" to setting.proxyAuthenticator,
        )
        return setting.copy(
            method = repaired.enumString("method", defaults.method),
            webServer = repaired.string("webServer"),
            secret = repaired.string("secret"),
            response = repaired.string("response"),
            proxyType = repaired.proxy("proxyType"),
            proxyHost = repaired.string("proxyHost"),
            proxyPort = repaired.string("proxyPort"),
            proxyAuthenticator = repaired.boolean("proxyAuthenticator", defaults.proxyAuthenticator),
        )
    }

    internal fun repairFields(vararg values: Pair<String, Any?>): RepairedFields {
        val names = values.map { it.first }
        val repaired = LinkedHashMap<String, Any?>()
        values.forEach { (name, value) -> repaired[name] = value }

        names.forEachIndexed { targetIndex, targetName ->
            val targetValue = repaired[targetName]
            if (!SenderSettingFieldRules.needsRepair(targetName, targetValue)) return@forEachIndexed
            for (sourceIndex in targetIndex + 1 until names.size) {
                val sourceName = names[sourceIndex]
                val sourceValue = repaired[sourceName]
                if (SenderSettingFieldRules.isBlankValue(sourceValue)) continue
                if (matchesField(targetName, sourceValue) && !matchesField(sourceName, sourceValue)) {
                    repaired[targetName] = sourceValue
                    repaired[sourceName] = SenderSettingFieldRules.blankReplacement(sourceValue)
                    break
                }
            }
        }
        return RepairedFields(repaired)
    }

    internal fun SenderSettingFieldRules.needsRepair(fieldName: String, value: Any?): Boolean {
        return SenderSettingFieldRules.hasStrongValidator(fieldName) && !matchesField(fieldName, value)
    }

    internal fun SenderSettingFieldRules.hasStrongValidator(fieldName: String): Boolean {
        return when (fieldName) {
            "method", "msgtype", "msgType", "msgKey", "type", "contentType", "recvType", "messageType", "parseMode", "proxyType", "receiveIdType",
            "encryptionProtocol", "transformation", "level", "uriType", "priority",
            "server", "webServer", "webhook", "webHook", "customizeAPI", "apiBase", "callbackUrl", "url", "website", "homeserver",
            "authEmail", "fromEmail", "toEmail", "host", "port", "proxyPort", "simSlot", "qos",
            "ssl", "startTls", "atAll", "proxyAuthenticator", "retained", "onlyNoNetwork",
            "apiToken", "chatId", "messageThreadId", "token", "secret", "sendKey", "accessToken", "roomId",
            "appSecret", "appKey", "appId", "corpID", "agentID", "receiveId" -> true
            else -> false
        }
    }

    internal fun matchesField(fieldName: String, value: Any?): Boolean {
        return when (fieldName) {
            "method" -> SenderSettingFieldRules.isHttpMethod(value) || SenderSettingFieldRules.isSocketMethod(value)
            "msgtype", "msgType", "msgKey" -> SenderSettingFieldRules.isMessageType(value)
            "type" -> SenderSettingFieldRules.isPushdeerType(value)
            "contentType" -> SenderSettingFieldRules.safeString(value).trim() in setOf("text", "markdown")
            "recvType" -> normalized(value) in setOf("user", "group")
            "messageType" -> SenderSettingFieldRules.safeString(value).trim() in setOf("text", "markdown")
            "parseMode" -> normalized(value) in setOf("html", "markdownv2")
            "proxyType" -> SenderSettingFieldRules.safeString(value).trim().uppercase() in setOf("DIRECT", "HTTP", "SOCKS") ||
                value is ProxyType
            "receiveIdType" -> normalized(value) in setOf("user_id", "open_id", "union_id", "email", "chat_id")
            "encryptionProtocol" -> SenderSettingFieldRules.safeString(value) in setOf("Plain", "S/MIME", "OpenPGP")
            "transformation" -> SenderSettingFieldRules.safeString(value) in setOf("none", "AES/GCM/NoPadding", "AES/CBC/PKCS5Padding")
            "level" -> normalized(value) in setOf("active", "time-sensitive", "timesensitive", "passive", "critical")
            "uriType" -> normalized(value) in setOf("tcp", "ssl", "ws", "wss")
            "priority" -> SenderSettingFieldRules.safeString(value).trim().toIntOrNull() in 1..5
            "server", "webServer", "webhook", "webHook", "customizeAPI", "apiBase", "callbackUrl", "url", "homeserver" ->
                    SenderSettingFieldRules.isUrlLike(value)
            "website" -> SenderSettingFieldRules.isUrlLike(value) || SenderSettingFieldRules.isHostLike(value)
            "authEmail", "fromEmail", "toEmail" -> SenderSettingFieldRules.isEmailLike(value)
            "host" -> SenderSettingFieldRules.isHostLike(value)
            "port", "proxyPort" -> SenderSettingFieldRules.isPortLike(value)
            "simSlot", "qos" -> SenderSettingFieldRules.safeString(value).trim().toIntOrNull() != null || value is Number
            "ssl", "startTls", "atAll", "proxyAuthenticator", "retained", "onlyNoNetwork" -> SenderSettingFieldRules.isBooleanLike(value)
            "apiToken" -> SenderSettingFieldRules.isTelegramBotToken(value)
            "chatId" -> SenderSettingFieldRules.isTelegramChatId(value)
            "messageThreadId" -> SenderSettingFieldRules.isTelegramThreadId(value)
            "roomId" -> SenderSettingFieldRules.isMatrixRoomId(value)
            "token", "sendKey", "appSecret", "appKey", "appId", "receiveId", "accessToken" -> SenderSettingFieldRules.isLikelyToken(value)
            "secret" -> SenderSettingFieldRules.isLikelySecret(value)
            "corpID" -> SenderSettingFieldRules.safeString(value).trim().startsWith("ww", ignoreCase = true)
            "agentID" -> SenderSettingFieldRules.safeString(value).trim().toLongOrNull() != null
            else -> false
        }
    }

    internal fun SenderSettingFieldRules.blankReplacement(value: Any?): Any? {
        return when (value) {
            is Boolean -> false
            is Number -> 0
            is ProxyType -> ProxyType.DIRECT
            else -> ""
        }
    }

    internal fun SenderSettingFieldRules.isBlankValue(value: Any?): Boolean {
        return when (value) {
            null -> true
            is String -> value.isBlank()
            is Map<*, *> -> value.isEmpty()
            is Iterable<*> -> !value.iterator().hasNext()
            is Array<*> -> value.isEmpty()
            else -> false
        }
    }


    private fun normalized(value: Any?): String = SenderSettingFieldRules.safeString(value).trim().lowercase()

    internal class RepairedFields(private val values: Map<String, Any?>) {
        fun string(name: String): String = SenderSettingFieldRules.safeString(values[name])

        fun enumString(name: String, defaultValue: String): String {
            val value = values[name]
            return if (matchesField(name, value)) SenderSettingFieldRules.safeString(value).ifBlank { defaultValue } else defaultValue
        }

        fun boolean(name: String, defaultValue: Boolean): Boolean = SenderSettingFieldRules.safeBoolean(values[name], defaultValue)

        fun int(name: String, defaultValue: Int): Int = SenderSettingFieldRules.safeInt(values[name], defaultValue)

        fun proxy(name: String): ProxyType = SenderSettingFieldRules.safeProxyType(values[name])
    }

}
