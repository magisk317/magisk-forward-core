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
import io.github.magisk317.forward.sender.config.QqBotSetting
import io.github.magisk317.forward.sender.config.ServerchanSetting
import io.github.magisk317.forward.sender.config.SmsSetting
import io.github.magisk317.forward.sender.config.SocketSetting
import io.github.magisk317.forward.sender.config.TelegramSetting
import io.github.magisk317.forward.sender.config.UrlSchemeSetting
import io.github.magisk317.forward.sender.config.WebhookSetting
import io.github.magisk317.forward.sender.config.WpushSetting
import io.github.magisk317.forward.sender.config.WxpusherSetting
import io.github.magisk317.forward.sender.config.WechatClawBotSetting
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

object SenderSettingSanitizer {
    private const val TELEGRAM_BOT_ID_MIN_LENGTH = 5
    private const val TELEGRAM_BOT_SECRET_MIN_LENGTH = 20

    fun sanitizeJsonLenient(type: Int, json: String): String {
        val rawJson = parseSettingJson(json)
        val canonicalJson = canonicalizeLegacyKeys(type, rawJson)
        val parseJson = canonicalJson?.toString() ?: json
        return when (type) {
            SenderType.DINGTALK_GROUP_ROBOT -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                DingtalkGroupRobotSetting.serializer(),
                ::sanitizeDingtalkGroupRobotSetting,
            )
            SenderType.EMAIL -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                EmailSetting.serializer(),
                ::sanitizeEmailSetting,
            )
            SenderType.BARK -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                BarkSetting.serializer(),
                ::sanitizeBarkSetting,
            )
            SenderType.WEBHOOK -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                WebhookSetting.serializer(),
                ::sanitizeWebhookSetting,
            )
            SenderType.WEWORK_ROBOT -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                WeworkRobotSetting.serializer(),
                ::sanitizeWeworkRobotSetting,
            )
            SenderType.WEWORK_AGENT -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                WeworkAgentSetting.serializer(),
                ::sanitizeWeworkAgentSetting,
            )
            SenderType.SERVERCHAN -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                ServerchanSetting.serializer(),
                ::sanitizeServerchanSetting,
            )
            SenderType.PUSHPLUS -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                PushplusSetting.serializer(),
                ::sanitizePushplusSetting,
            )
            SenderType.WPUSH -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                WpushSetting.serializer(),
                ::sanitizeWpushSetting,
            )
            SenderType.WXPUSHER -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                WxpusherSetting.serializer(),
                ::sanitizeWxpusherSetting,
            )
            SenderType.TELEGRAM -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                TelegramSetting.serializer(),
                ::sanitizeTelegramSetting,
            )
            SenderType.SMS -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                SmsSetting.serializer(),
                ::sanitizeSmsSetting,
            )
            SenderType.FEISHU -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                FeishuSetting.serializer(),
                ::sanitizeFeishuSetting,
            )
            SenderType.GOTIFY -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                GotifySetting.serializer(),
                ::sanitizeGotifySetting,
            )
            SenderType.DINGTALK_INNER_ROBOT -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                DingtalkInnerRobotSetting.serializer(),
                ::sanitizeDingtalkInnerRobotSetting,
            )
            SenderType.FEISHU_APP -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                FeishuAppSetting.serializer(),
                ::sanitizeFeishuAppSetting,
            )
            SenderType.URL_SCHEME -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                UrlSchemeSetting.serializer(),
                ::sanitizeUrlSchemeSetting,
            )
            SenderType.SOCKET -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                SocketSetting.serializer(),
                ::sanitizeSocketSetting,
            )
            SenderType.NTFY -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                NtfySetting.serializer(),
                ::sanitizeNtfySetting,
            )
            SenderType.PUSHDEER -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                PushdeerSetting.serializer(),
                ::sanitizePushdeerSetting,
            )
            SenderType.YUNHU -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                YunhuSetting.serializer(),
                ::sanitizeYunhuSetting,
            )
            SenderType.MATRIX -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                MatrixSetting.serializer(),
                ::sanitizeMatrixSetting,
            )
            SenderType.QQ_BOT -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                QqBotSetting.serializer(),
                ::sanitizeQqBotSetting,
            )
            SenderType.WECHAT_CLAWBOT -> sanitizeSettingJson(
                parseJson,
                canonicalJson,
                WechatClawBotSetting.serializer(),
                ::sanitizeWechatClawBotSetting,
            )

            else -> if (json.isBlank()) "" else json
        }
    }

    private fun <T> sanitizeSettingJson(
        json: String,
        rawJson: JsonObject?,
        serializer: KSerializer<T>,
        sanitizer: (T?, JsonObject?) -> T,
    ): String {
        return SenderSettingJson.encode(serializer, sanitizer(SenderSettingFieldRules.parseSetting(json, serializer), rawJson))
    }

    fun sanitizeDingtalkGroupRobotSetting(
        raw: DingtalkGroupRobotSetting?,
        rawJson: JsonObject? = null,
    ): DingtalkGroupRobotSetting {
        val defaults = DingtalkGroupRobotSetting()
        val setting = DingtalkGroupRobotSetting(
            token = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.token, rawJson, "token")),
            secret = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.secret, rawJson, "secret")),
            atAll = SenderSettingFieldRules.safeBoolean(SenderSettingFieldRules.resolveValue(raw?.atAll, rawJson, "atAll"), defaults.atAll),
            atMobiles = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.atMobiles, rawJson, "atMobiles")),
            atDingtalkIds = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.atDingtalkIds, rawJson, "atDingtalkIds")),
            msgtype = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.msgtype, rawJson, "msgtype")).ifBlank { defaults.msgtype },
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
        )
        val repaired = SenderSettingRepair.repairFields(
            "token" to setting.token,
            "secret" to setting.secret,
            "msgtype" to setting.msgtype,
        )
        return setting.copy(
            token = repaired.string("token"),
            secret = repaired.string("secret"),
            msgtype = repaired.enumString("msgtype", defaults.msgtype),
        )
    }

    fun sanitizeEmailSetting(raw: EmailSetting?, rawJson: JsonObject? = null): EmailSetting {
        val defaults = EmailSetting()
        val fromEmail = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.fromEmail, rawJson, "fromEmail"))
        val authEmail = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.authEmail, rawJson, "authEmail")).ifBlank { fromEmail }
        val alias = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.fromEmailAlias, rawJson, "fromEmailAlias"))
            .ifBlank { SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.nickname, rawJson, "nickname")) }
        val setting = EmailSetting(
            mailType = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.mailType, rawJson, "mailType")),
            authEmail = authEmail,
            fromEmail = fromEmail,
            pwd = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.pwd, rawJson, "pwd")),
            nickname = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.nickname, rawJson, "nickname")).ifBlank { alias },
            host = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.host, rawJson, "host")),
            port = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.port, rawJson, "port")),
            ssl = SenderSettingFieldRules.safeBoolean(SenderSettingFieldRules.resolveValue(raw?.ssl, rawJson, "ssl"), defaults.ssl),
            startTls = SenderSettingFieldRules.safeBoolean(SenderSettingFieldRules.resolveValue(raw?.startTls, rawJson, "startTls"), defaults.startTls),
            title = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.title, rawJson, "title")),
            recipients = SenderSettingFieldRules.safeEmailRecipients(SenderSettingFieldRules.resolveValue(raw?.recipients, rawJson, "recipients")),
            toEmail = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.toEmail, rawJson, "toEmail")),
            keystore = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.keystore, rawJson, "keystore")),
            password = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.password, rawJson, "password")),
            encryptionProtocol = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(raw?.encryptionProtocol, rawJson, "encryptionProtocol"),
            )

                .ifBlank { defaults.encryptionProtocol },
            fromEmailAlias = alias,
            authMethod = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.authMethod, rawJson, "authMethod"))
                .ifBlank { defaults.authMethod },
            oauth2ClientId = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.oauth2ClientId, rawJson, "oauth2ClientId")),
            oauth2TenantId = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.oauth2TenantId, rawJson, "oauth2TenantId")),
            oauth2CredentialId = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(raw?.oauth2CredentialId, rawJson, "oauth2CredentialId"),
            ),

        )
        val repaired = SenderSettingRepair.repairFields(
            "authEmail" to setting.authEmail,
            "fromEmail" to setting.fromEmail,
            "host" to setting.host,
            "port" to setting.port,
            "ssl" to setting.ssl,
            "startTls" to setting.startTls,
            "toEmail" to setting.toEmail,
            "encryptionProtocol" to setting.encryptionProtocol,
            "authMethod" to setting.authMethod,
        )
        return setting.copy(
            authEmail = repaired.string("authEmail"),
            fromEmail = repaired.string("fromEmail"),
            host = repaired.string("host"),
            port = repaired.string("port"),
            ssl = repaired.boolean("ssl", defaults.ssl),
            startTls = repaired.boolean("startTls", defaults.startTls),
            toEmail = repaired.string("toEmail"),
            encryptionProtocol = repaired.enumString("encryptionProtocol", defaults.encryptionProtocol),
            authMethod = repaired.enumString("authMethod", defaults.authMethod),
            oauth2ClientId = repaired.string("oauth2ClientId"),
            oauth2TenantId = repaired.string("oauth2TenantId"),
            oauth2CredentialId = repaired.string("oauth2CredentialId"),
        )
    }

    fun sanitizeBarkSetting(raw: BarkSetting?, rawJson: JsonObject? = null): BarkSetting {
        val defaults = BarkSetting()
        val setting = BarkSetting(
            server = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.server, rawJson, "server")),
            group = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.group, rawJson, "group")),
            icon = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.icon, rawJson, "icon")),
            sound = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.sound, rawJson, "sound")),
            badge = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.badge, rawJson, "badge")),
            url = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.url, rawJson, "url")),
            level = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.level, rawJson, "level")).ifBlank { defaults.level },
            title = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.title, rawJson, "title")),
            transformation = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.transformation, rawJson, "transformation"))
                .ifBlank { defaults.transformation },
            key = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.key, rawJson, "key")),
            iv = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.iv, rawJson, "iv")),
            call = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.call, rawJson, "call")),
            autoCopy = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.autoCopy, rawJson, "autoCopy")),
        )
        val repaired = SenderSettingRepair.repairFields(
            "server" to setting.server,
            "url" to setting.url,
            "level" to setting.level,
            "transformation" to setting.transformation,
        )
        return setting.copy(
            server = repaired.string("server"),
            url = repaired.string("url"),
            level = repaired.enumString("level", defaults.level),
            transformation = repaired.enumString("transformation", defaults.transformation),
        )
    }

    fun sanitizeWebhookSetting(raw: WebhookSetting?, rawJson: JsonObject? = null): WebhookSetting {
        val defaults = WebhookSetting()
        val setting = WebhookSetting(
            method = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.method, rawJson, "method")).ifBlank { defaults.method },
            webServer = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.webServer, rawJson, "webServer")),
            secret = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.secret, rawJson, "secret")),
            response = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.response, rawJson, "response")),
            webParams = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.webParams, rawJson, "webParams")),
            headers = SenderSettingFieldRules.safeMapStringString(SenderSettingFieldRules.resolveValue(raw?.headers, rawJson, "headers")),
            proxyType = SenderSettingFieldRules.safeProxyType(SenderSettingFieldRules.resolveValue(raw?.proxyType, rawJson, "proxyType")),
            proxyHost = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyHost, rawJson, "proxyHost")),
            proxyPort = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyPort, rawJson, "proxyPort")),
            proxyAuthenticator = SenderSettingFieldRules.safeBoolean(
                SenderSettingFieldRules.resolveValue(raw?.proxyAuthenticator, rawJson, "proxyAuthenticator"),
                defaults.proxyAuthenticator,
            ),
            proxyUsername = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyUsername, rawJson, "proxyUsername")),
            proxyPassword = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyPassword, rawJson, "proxyPassword")),
            clientCert = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.clientCert, rawJson, "clientCert")),
            clientCertPassword = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(raw?.clientCertPassword, rawJson, "clientCertPassword"),
            ),

            caCert = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.caCert, rawJson, "caCert")),
            channelRegex = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.channelRegex, rawJson, "channelRegex")),
        )
        return SenderSettingRepair.repairWebhookSetting(setting)
    }

    fun sanitizeWeworkRobotSetting(raw: WeworkRobotSetting?, rawJson: JsonObject? = null): WeworkRobotSetting {
        val defaults = WeworkRobotSetting()
        val setting = WeworkRobotSetting(
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
            webHook = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.webHook, rawJson, "webHook")),
            msgType = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.msgType, rawJson, "msgType")).ifBlank { defaults.msgType },
            atAll = SenderSettingFieldRules.safeBoolean(SenderSettingFieldRules.resolveValue(raw?.atAll, rawJson, "atAll"), defaults.atAll),
            atUserIds = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.atUserIds, rawJson, "atUserIds")),
            atMobiles = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.atMobiles, rawJson, "atMobiles")),
        )
        val repaired = SenderSettingRepair.repairFields(
            "webHook" to setting.webHook,
            "msgType" to setting.msgType,
            "atAll" to setting.atAll,
        )
        return setting.copy(
            webHook = repaired.string("webHook"),
            msgType = repaired.enumString("msgType", defaults.msgType),
            atAll = repaired.boolean("atAll", defaults.atAll),
        )
    }

    fun sanitizeWeworkAgentSetting(raw: WeworkAgentSetting?, rawJson: JsonObject? = null): WeworkAgentSetting {
        val defaults = WeworkAgentSetting()
        val setting = WeworkAgentSetting(
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
            corpID = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.corpID, rawJson, "corpID")),
            agentID = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.agentID, rawJson, "agentID")),
            secret = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.secret, rawJson, "secret")),
            atAll = SenderSettingFieldRules.safeBoolean(SenderSettingFieldRules.resolveValue(raw?.atAll, rawJson, "atAll"), defaults.atAll),
            toUser = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.toUser, rawJson, "toUser")).ifBlank { defaults.toUser },
            toParty = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.toParty, rawJson, "toParty")),
            toTag = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.toTag, rawJson, "toTag")),
            proxyType = SenderSettingFieldRules.safeProxyType(SenderSettingFieldRules.resolveValue(raw?.proxyType, rawJson, "proxyType")),
            proxyHost = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyHost, rawJson, "proxyHost")),
            proxyPort = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyPort, rawJson, "proxyPort")),
            proxyAuthenticator = SenderSettingFieldRules.safeBoolean(
                SenderSettingFieldRules.resolveValue(raw?.proxyAuthenticator, rawJson, "proxyAuthenticator"),
                defaults.proxyAuthenticator,
            ),
            proxyUsername = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyUsername, rawJson, "proxyUsername")),
            proxyPassword = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyPassword, rawJson, "proxyPassword")),
            customizeAPI = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.customizeAPI, rawJson, "customizeAPI"))
                .ifBlank { defaults.customizeAPI },
        )
        val repaired = SenderSettingRepair.repairFields(
            "corpID" to setting.corpID,
            "agentID" to setting.agentID,
            "secret" to setting.secret,
            "atAll" to setting.atAll,
            "proxyType" to setting.proxyType,
            "proxyHost" to setting.proxyHost,
            "proxyPort" to setting.proxyPort,
            "proxyAuthenticator" to setting.proxyAuthenticator,
            "customizeAPI" to setting.customizeAPI,
        )
        return setting.copy(
            corpID = repaired.string("corpID"),
            agentID = repaired.string("agentID"),
            secret = repaired.string("secret"),
            atAll = repaired.boolean("atAll", defaults.atAll),
            proxyType = repaired.proxy("proxyType"),
            proxyHost = repaired.string("proxyHost"),
            proxyPort = repaired.string("proxyPort"),
            proxyAuthenticator = repaired.boolean("proxyAuthenticator", defaults.proxyAuthenticator),
            customizeAPI = repaired.string("customizeAPI").ifBlank { defaults.customizeAPI },
        )
    }

    fun sanitizeServerchanSetting(raw: ServerchanSetting?, rawJson: JsonObject? = null): ServerchanSetting {
        val setting = ServerchanSetting(
            sendKey = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.sendKey, rawJson, "sendKey")),
            channel = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.channel, rawJson, "channel")),
            openid = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.openid, rawJson, "openid")),
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
        )
        val repaired = SenderSettingRepair.repairFields(
            "sendKey" to setting.sendKey,
            "channel" to setting.channel,
            "openid" to setting.openid,
        )
        return setting.copy(
            sendKey = repaired.string("sendKey"),
            channel = repaired.string("channel"),
            openid = repaired.string("openid"),
        )
    }

    fun sanitizeWpushSetting(raw: WpushSetting?, rawJson: JsonObject? = null): WpushSetting {
        val defaults = WpushSetting()
        val setting = WpushSetting(
            apiKey = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.apiKey, rawJson, "apiKey")),
            channel = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.channel, rawJson, "channel")),
            topicCode = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.topicCode, rawJson, "topicCode")),
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
        )
        val repaired = SenderSettingRepair.repairFields("apiKey" to setting.apiKey, "channel" to setting.channel, "topicCode" to setting.topicCode)
        return setting.copy(
            apiKey = repaired.string("apiKey"),
            channel = repaired.string("channel").ifBlank { defaults.channel },
            topicCode = repaired.string("topicCode"),
        )
    }

    fun sanitizeWxpusherSetting(raw: WxpusherSetting?, rawJson: JsonObject? = null): WxpusherSetting {
        val defaults = WxpusherSetting()
        val setting = WxpusherSetting(
            appToken = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.appToken, rawJson, "appToken")),
            uids = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.uids, rawJson, "uids")),
            topicIds = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.topicIds, rawJson, "topicIds")),
            spt = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.spt, rawJson, "spt")),
            contentType = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.contentType, rawJson, "contentType")),
            summary = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.summary, rawJson, "summary")),
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
            channelRegex = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(raw?.channelRegex, rawJson, "channelRegex"),
            ),
        )
        val repaired = SenderSettingRepair.repairFields(
            "appToken" to setting.appToken, "uids" to setting.uids, "topicIds" to setting.topicIds,
            "spt" to setting.spt, "contentType" to setting.contentType,
        )
        return setting.copy(
            appToken = repaired.string("appToken"), uids = repaired.string("uids"), topicIds = repaired.string("topicIds"),
            spt = repaired.string("spt"), contentType = repaired.string("contentType").ifBlank { defaults.contentType },
            channelRegex = setting.channelRegex,
        )
    }

    fun sanitizePushplusSetting(raw: PushplusSetting?, rawJson: JsonObject? = null): PushplusSetting {
        val defaults = PushplusSetting()
        val setting = PushplusSetting(
            website = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.website, rawJson, "website")).ifBlank { defaults.website },
            token = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.token, rawJson, "token")),
            topic = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.topic, rawJson, "topic")),
            template = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.template, rawJson, "template")),
            channel = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.channel, rawJson, "channel")),
            webhook = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.webhook, rawJson, "webhook")),
            callbackUrl = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.callbackUrl, rawJson, "callbackUrl")),
            validTime = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.validTime, rawJson, "validTime")),
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
        )
        val repaired = SenderSettingRepair.repairFields(
            "website" to setting.website,
            "token" to setting.token,
            "webhook" to setting.webhook,
            "callbackUrl" to setting.callbackUrl,
            "validTime" to setting.validTime,
        )
        return setting.copy(
            website = repaired.string("website").ifBlank { defaults.website },
            token = repaired.string("token"),
            webhook = repaired.string("webhook"),
            callbackUrl = repaired.string("callbackUrl"),
            validTime = repaired.string("validTime"),
        )
    }

    fun sanitizePushdeerSetting(raw: PushdeerSetting?, rawJson: kotlinx.serialization.json.JsonObject? = null): PushdeerSetting {
        val defaults = PushdeerSetting()
        val setting = PushdeerSetting(
            server = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.server, rawJson, "server")),
            pushkey = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.pushkey, rawJson, "pushkey")),
            type = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.type, rawJson, "type")),
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
        )
        val repaired = SenderSettingRepair.repairFields(
            "server" to setting.server,
            "pushkey" to setting.pushkey,
            "type" to setting.type,
            "titleTemplate" to setting.titleTemplate,
        )
        return PushdeerSetting(
            server = repaired.string("server").ifBlank { defaults.server },
            pushkey = repaired.string("pushkey"),
            type = repaired.enumString("type", defaults.type),
            titleTemplate = repaired.string("titleTemplate"),
        )
    }

    fun sanitizeYunhuSetting(raw: YunhuSetting?, rawJson: JsonObject? = null): YunhuSetting {
        val defaults = YunhuSetting()
        val setting = YunhuSetting(
            token = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.token, rawJson, "token")),
            recvId = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.recvId, rawJson, "recvId")),
            recvType = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(raw?.recvType, rawJson, "recvType"),
            ).ifBlank { defaults.recvType },

            contentType = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(raw?.contentType, rawJson, "contentType"),
            ).ifBlank { defaults.contentType },

            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
        )
        val repaired = SenderSettingRepair.repairFields(
            "token" to setting.token,
            "recvId" to setting.recvId,
            "recvType" to setting.recvType,
            "contentType" to setting.contentType,
        )
        return setting.copy(
            token = repaired.string("token"),
            recvId = repaired.string("recvId"),
            recvType = repaired.enumString("recvType", defaults.recvType),
            contentType = repaired.enumString("contentType", defaults.contentType),
        )
    }

    fun sanitizeQqBotSetting(raw: QqBotSetting?, rawJson: JsonObject? = null): QqBotSetting {
        val defaults = QqBotSetting()
        val setting = QqBotSetting(
            appId = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.appId, rawJson, "appId")),
            appSecret = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.appSecret, rawJson, "appSecret")),
            targetType = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(raw?.targetType, rawJson, "targetType"),
            ).trim().lowercase().ifBlank { defaults.targetType },
            targetId = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.targetId, rawJson, "targetId")),
            msgType = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.msgType, rawJson, "msgType")).ifBlank { defaults.msgType },
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
        )
        val repaired = SenderSettingRepair.repairFields(
            "appId" to setting.appId,
            "appSecret" to setting.appSecret,
            "targetType" to setting.targetType,
            "targetId" to setting.targetId,
            "msgType" to setting.msgType,
        )
        return setting.copy(
            appId = repaired.string("appId"),
            appSecret = repaired.string("appSecret"),
            targetType = repaired.string("targetType").ifBlank { defaults.targetType },
            targetId = repaired.string("targetId"),
            msgType = repaired.enumString("msgType", defaults.msgType),
        )
    }

    fun sanitizeWechatClawBotSetting(raw: WechatClawBotSetting?, rawJson: JsonObject? = null): WechatClawBotSetting {
        val defaults = WechatClawBotSetting()
        return WechatClawBotSetting(
            botToken = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.botToken, rawJson, "botToken")),
            ilinkUserId = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.ilinkUserId, rawJson, "ilinkUserId")),
            apiBaseUrl = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(raw?.apiBaseUrl, rawJson, "apiBaseUrl"),
            ).ifBlank { defaults.apiBaseUrl },
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
        )
    }

    fun sanitizeMatrixSetting(raw: MatrixSetting?, rawJson: JsonObject? = null): MatrixSetting {
        val defaults = MatrixSetting()
        val setting = MatrixSetting(
            homeserver = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(raw?.homeserver, rawJson, "homeserver"),
            ).ifBlank { defaults.homeserver },

            roomId = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.roomId, rawJson, "roomId")),
            messageType = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(raw?.messageType, rawJson, "messageType"),
            ).ifBlank { defaults.messageType },

            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
            username = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.username, rawJson, "username")),
            password = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.password, rawJson, "password")),
            proxyType = SenderSettingFieldRules.safeProxyType(SenderSettingFieldRules.resolveValue(raw?.proxyType, rawJson, "proxyType")),
            proxyHost = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyHost, rawJson, "proxyHost")),
            proxyPort = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyPort, rawJson, "proxyPort")),
            proxyAuthenticator = SenderSettingFieldRules.safeBoolean(
                SenderSettingFieldRules.resolveValue(raw?.proxyAuthenticator, rawJson, "proxyAuthenticator"),
                defaults.proxyAuthenticator,
            ),
            proxyUsername = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyUsername, rawJson, "proxyUsername")),
            proxyPassword = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyPassword, rawJson, "proxyPassword")),
        )
        val repaired = SenderSettingRepair.repairFields(
            "homeserver" to setting.homeserver,
            "roomId" to setting.roomId,
            "messageType" to setting.messageType,
            "titleTemplate" to setting.titleTemplate,
            "proxyType" to setting.proxyType,
            "proxyHost" to setting.proxyHost,
            "proxyPort" to setting.proxyPort,
            "proxyAuthenticator" to setting.proxyAuthenticator,
            "proxyUsername" to setting.proxyUsername,
            "proxyPassword" to setting.proxyPassword,
        )
        return setting.copy(
            homeserver = repaired.string("homeserver").ifBlank { defaults.homeserver },
            roomId = repaired.string("roomId"),
            messageType = repaired.enumString("messageType", defaults.messageType),
            titleTemplate = repaired.string("titleTemplate"),
            username = setting.username, // Keep original
            password = setting.password, // Keep original
            proxyType = repaired.proxy("proxyType"),
            proxyHost = repaired.string("proxyHost"),
            proxyPort = repaired.string("proxyPort"),
            proxyAuthenticator = repaired.boolean("proxyAuthenticator", defaults.proxyAuthenticator),
            proxyUsername = repaired.string("proxyUsername"),
            proxyPassword = repaired.string("proxyPassword"),
        )
    }

    fun sanitizeTelegramSetting(raw: TelegramSetting?, rawJson: JsonObject? = null): TelegramSetting {
        val defaults = TelegramSetting()
        val setting = TelegramSetting(
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
            apiBase = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.apiBase, rawJson, "apiBase")).ifBlank { defaults.apiBase },
            method = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.method, rawJson, "method")).ifBlank { defaults.method },
            apiToken = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.apiToken, rawJson, "apiToken")),
            chatId = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.chatId, rawJson, "chatId")),
            messageThreadId = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(
                    raw?.messageThreadId,
                    rawJson,
                    "messageThreadId",
                    "topicId",
                    "topic_id",
                    "message_thread_id",
                ),
            ),
            proxyType = SenderSettingFieldRules.safeProxyType(SenderSettingFieldRules.resolveValue(raw?.proxyType, rawJson, "proxyType")),
            proxyHost = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyHost, rawJson, "proxyHost")),
            proxyPort = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyPort, rawJson, "proxyPort")),
            proxyAuthenticator = SenderSettingFieldRules.safeBoolean(
                SenderSettingFieldRules.resolveValue(raw?.proxyAuthenticator, rawJson, "proxyAuthenticator"),
                defaults.proxyAuthenticator,
            ),
            proxyUsername = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyUsername, rawJson, "proxyUsername")),
            proxyPassword = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyPassword, rawJson, "proxyPassword")),
            parseMode = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(raw?.parseMode, rawJson, "parseMode"),
            ).ifBlank { defaults.parseMode },

        )
        return SenderSettingRepair.repairTelegramSetting(setting)
    }

    fun sanitizeSmsSetting(raw: SmsSetting?, rawJson: JsonObject? = null): SmsSetting {
        val defaults = SmsSetting()
        val setting = SmsSetting(
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
            simSlot = SenderSettingFieldRules.safeInt(SenderSettingFieldRules.resolveValue(raw?.simSlot, rawJson, "simSlot"), defaults.simSlot),
            mobiles = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.mobiles, rawJson, "mobiles")),
            onlyNoNetwork = SenderSettingFieldRules.safeBoolean(
                SenderSettingFieldRules.resolveValue(raw?.onlyNoNetwork, rawJson, "onlyNoNetwork"),
                defaults.onlyNoNetwork,
            ),
        )
        val repaired = SenderSettingRepair.repairFields(
            "simSlot" to setting.simSlot,
            "mobiles" to setting.mobiles,
            "onlyNoNetwork" to setting.onlyNoNetwork,
        )
        return setting.copy(
            simSlot = repaired.int("simSlot", defaults.simSlot),
            mobiles = repaired.string("mobiles"),
            onlyNoNetwork = repaired.boolean("onlyNoNetwork", defaults.onlyNoNetwork),
        )
    }

    fun sanitizeFeishuSetting(raw: FeishuSetting?, rawJson: JsonObject? = null): FeishuSetting {
        val defaults = FeishuSetting()
        val setting = FeishuSetting(
            webhook = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.webhook, rawJson, "webhook")),
            secret = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.secret, rawJson, "secret")),
            msgType = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.msgType, rawJson, "msgType")).ifBlank { defaults.msgType },
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
            messageCard = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.messageCard, rawJson, "messageCard")),
        )
        return SenderSettingRepair.repairFeishuSetting(setting)
    }

    fun sanitizeGotifySetting(raw: GotifySetting?, rawJson: JsonObject? = null): GotifySetting {
        val setting = GotifySetting(
            webServer = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.webServer, rawJson, "webServer")),
            title = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.title, rawJson, "title")),
            priority = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.priority, rawJson, "priority")),
        )
        val repaired = SenderSettingRepair.repairFields(
            "webServer" to setting.webServer,
            "priority" to setting.priority,
        )
        return setting.copy(
            webServer = repaired.string("webServer"),
            priority = repaired.string("priority"),
        )
    }

    fun sanitizeNtfySetting(raw: NtfySetting?, rawJson: JsonObject? = null): NtfySetting {
        val defaults = NtfySetting()
        val setting = NtfySetting(
            server = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.server, rawJson, "server")),
            topic = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.topic, rawJson, "topic")),
            token = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.token, rawJson, "token")),
            title = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.title, rawJson, "title")),
            priority = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(raw?.priority, rawJson, "priority"),
            ).ifBlank { defaults.priority },

            tags = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.tags, rawJson, "tags")),
            clientCert = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.clientCert, rawJson, "clientCert")),
            clientCertPassword = SenderSettingFieldRules.safeString(
                SenderSettingFieldRules.resolveValue(raw?.clientCertPassword, rawJson, "clientCertPassword"),
            ),

            caCert = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.caCert, rawJson, "caCert")),
        )
        val repaired = SenderSettingRepair.repairFields(
            "server" to setting.server,
            "topic" to setting.topic,
            "token" to setting.token,
            "priority" to setting.priority,
        )
        return setting.copy(
            server = repaired.string("server"),
            topic = repaired.string("topic"),
            token = repaired.string("token"),
            priority = repaired.enumString("priority", defaults.priority),
        )
    }

    fun sanitizeDingtalkInnerRobotSetting(
        raw: DingtalkInnerRobotSetting?,
        rawJson: JsonObject? = null,
    ): DingtalkInnerRobotSetting {
        val defaults = DingtalkInnerRobotSetting()
        val setting = DingtalkInnerRobotSetting(
            agentID = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.agentID, rawJson, "agentID")),
            appKey = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.appKey, rawJson, "appKey")),
            appSecret = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.appSecret, rawJson, "appSecret")),
            userIds = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.userIds, rawJson, "userIds")),
            msgKey = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.msgKey, rawJson, "msgKey")).ifBlank { defaults.msgKey },
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
            proxyType = SenderSettingFieldRules.safeProxyType(SenderSettingFieldRules.resolveValue(raw?.proxyType, rawJson, "proxyType")),
            proxyHost = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyHost, rawJson, "proxyHost")),
            proxyPort = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyPort, rawJson, "proxyPort")),
            proxyAuthenticator = SenderSettingFieldRules.safeBoolean(
                SenderSettingFieldRules.resolveValue(raw?.proxyAuthenticator, rawJson, "proxyAuthenticator"),
                defaults.proxyAuthenticator,
            ),
            proxyUsername = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyUsername, rawJson, "proxyUsername")),
            proxyPassword = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.proxyPassword, rawJson, "proxyPassword")),
        )
        val repaired = SenderSettingRepair.repairFields(
            "agentID" to setting.agentID,
            "appKey" to setting.appKey,
            "appSecret" to setting.appSecret,
            "userIds" to setting.userIds,
            "msgKey" to setting.msgKey,
            "proxyType" to setting.proxyType,
            "proxyHost" to setting.proxyHost,
            "proxyPort" to setting.proxyPort,
            "proxyAuthenticator" to setting.proxyAuthenticator,
        )
        return setting.copy(
            agentID = repaired.string("agentID"),
            appKey = repaired.string("appKey"),
            appSecret = repaired.string("appSecret"),
            userIds = repaired.string("userIds"),
            msgKey = repaired.enumString("msgKey", defaults.msgKey),
            proxyType = repaired.proxy("proxyType"),
            proxyHost = repaired.string("proxyHost"),
            proxyPort = repaired.string("proxyPort"),
            proxyAuthenticator = repaired.boolean("proxyAuthenticator", defaults.proxyAuthenticator),
        )
    }

    fun sanitizeFeishuAppSetting(raw: FeishuAppSetting?, rawJson: JsonObject? = null): FeishuAppSetting {
        val defaults = FeishuAppSetting()
        val setting = FeishuAppSetting(
            appId = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.appId, rawJson, "appId")),
            appSecret = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.appSecret, rawJson, "appSecret")),
            receiveId = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.receiveId, rawJson, "receiveId")),
            msgType = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.msgType, rawJson, "msgType")).ifBlank { defaults.msgType },
            titleTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.titleTemplate, rawJson, "titleTemplate")),
            receiveIdType = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.receiveIdType, rawJson, "receiveIdType"))
                .ifBlank { defaults.receiveIdType },
            messageCard = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.messageCard, rawJson, "messageCard")),
        )
        val repaired = SenderSettingRepair.repairFields(
            "appId" to setting.appId,
            "appSecret" to setting.appSecret,
            "receiveId" to setting.receiveId,
            "msgType" to setting.msgType,
            "receiveIdType" to setting.receiveIdType,
        )
        return setting.copy(
            appId = repaired.string("appId"),
            appSecret = repaired.string("appSecret"),
            receiveId = repaired.string("receiveId"),
            msgType = repaired.enumString("msgType", defaults.msgType),
            receiveIdType = repaired.enumString("receiveIdType", defaults.receiveIdType),
        )
    }

    fun sanitizeUrlSchemeSetting(raw: UrlSchemeSetting?, rawJson: JsonObject? = null): UrlSchemeSetting {
        return UrlSchemeSetting(
            urlScheme = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.urlScheme, rawJson, "urlScheme")),
        )
    }

    fun sanitizeSocketSetting(raw: SocketSetting?, rawJson: JsonObject? = null): SocketSetting {
        val defaults = SocketSetting()
        val setting = SocketSetting(
            method = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.method, rawJson, "method")).ifBlank { defaults.method },
            address = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.address, rawJson, "address")),
            port = SenderSettingFieldRules.safeInt(SenderSettingFieldRules.resolveValue(raw?.port, rawJson, "port"), defaults.port),
            msgTemplate = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.msgTemplate, rawJson, "msgTemplate")),
            secret = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.secret, rawJson, "secret")),
            response = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.response, rawJson, "response")),
            username = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.username, rawJson, "username")),
            password = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.password, rawJson, "password")),
            inCharset = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.inCharset, rawJson, "inCharset")),
            outCharset = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.outCharset, rawJson, "outCharset")),
            inMessageTopic = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.inMessageTopic, rawJson, "inMessageTopic")),
            outMessageTopic = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.outMessageTopic, rawJson, "outMessageTopic")),
            uriType = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.uriType, rawJson, "uriType")).ifBlank { defaults.uriType },
            path = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.path, rawJson, "path")),
            clientId = SenderSettingFieldRules.safeString(SenderSettingFieldRules.resolveValue(raw?.clientId, rawJson, "clientId")),
            qos = SenderSettingFieldRules.safeInt(SenderSettingFieldRules.resolveValue(raw?.qos, rawJson, "qos"), defaults.qos),
            retained = SenderSettingFieldRules.safeBoolean(SenderSettingFieldRules.resolveValue(raw?.retained, rawJson, "retained"), defaults.retained),
        )
        val repaired = SenderSettingRepair.repairFields(
            "method" to setting.method,
            "address" to setting.address,
            "port" to setting.port,
            "uriType" to setting.uriType,
            "qos" to setting.qos,
            "retained" to setting.retained,
        )
        return setting.copy(
            method = repaired.enumString("method", defaults.method),
            address = repaired.string("address"),
            port = repaired.int("port", defaults.port),
            uriType = repaired.enumString("uriType", defaults.uriType),
            qos = repaired.int("qos", defaults.qos),
            retained = repaired.boolean("retained", defaults.retained),
        )
    }

    private fun canonicalizeLegacyKeys(type: Int, rawJson: JsonObject?): JsonObject? {
        if (rawJson == null) return null
        val specs = SenderSettingSchemas.fieldsFor(type)
        if (specs.isEmpty()) return rawJson
        return buildJsonObject {
            specs.forEach { spec ->
                SenderSettingFieldRules.firstFieldElement(rawJson, spec.name, *spec.aliases.toTypedArray())?.let { element ->
                    put(spec.name, element)
                }
            }
        }
    }

    internal fun parseSettingJson(json: String): JsonObject? {
        return SenderSettingJson.parseObject(json)
    }

}
