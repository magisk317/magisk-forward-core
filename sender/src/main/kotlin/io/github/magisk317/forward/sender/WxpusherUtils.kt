package io.github.magisk317.forward.sender

import io.github.magisk317.forward.engine.model.MsgInfo
import io.github.magisk317.forward.net.HttpUtils
import io.github.magisk317.forward.sender.config.WxpusherSetting
import io.github.magisk317.forward.sender.result.WxpusherResult
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.JsonPrimitive

object WxpusherUtils {
    private const val TAG = "WxpusherUtils"
    private const val STANDARD_ENDPOINT = "https://wxpusher.zjiecode.com/api/send/message"
    private const val SIMPLE_ENDPOINT = "https://wxpusher.zjiecode.com/api/send/message/simple-push"
    private const val SUCCESS_CODE = 1000L

    suspend fun sendMsg(setting: WxpusherSetting, msgInfo: MsgInfo) {
        SenderTelemetry.trace(senderType = "wxpusher", stage = "wxpusher_send") {
            val simple = setting.spt.trim()
            val appToken = setting.appToken.trim()
            val uids = csv(setting.uids)
            val topicIds = csv(setting.topicIds)
            require((simple.isNotEmpty()) xor (appToken.isNotEmpty())) {
                "WxPusher 必须在 SPT 简易模式或 AppToken 标准模式中选择一种"
            }
            require(simple.isNotEmpty() || uids.isNotEmpty() || topicIds.isNotEmpty()) {
                "WxPusher 标准模式至少需要 UID 或主题 ID"
            }
            val contentType = setting.contentType.trim().ifBlank { "1" }.toIntOrNull()
                ?.takeIf { it in 1..3 }
                ?: throw IllegalArgumentException("WxPusher contentType 仅支持 1、2、3")
            val transformedInfo = msgInfo.copy(content = ChannelContentTransform.apply(msgInfo.content, setting.channelRegex))
            val title = SenderTemplateRenderer.renderTitle(setting.titleTemplate, transformedInfo)
            val summary = ChannelContentTransform.apply(setting.summary.trim().ifBlank { title }, setting.channelRegex)
            val request = buildJsonObject {
                if (simple.isNotEmpty()) {
                    put("spt", simple)
                } else {
                    put("appToken", appToken)
                    put("uids", buildJsonArray { uids.forEach { add(JsonPrimitive(it)) } })
                    put("topicIds", buildJsonArray { topicIds.mapNotNull(String::toLongOrNull).forEach { add(JsonPrimitive(it)) } })
                }
                put("content", transformedInfo.content)
                put("summary", summary)
                put("contentType", contentType)
            }
            val endpoint = if (simple.isNotEmpty()) SIMPLE_ENDPOINT else STANDARD_ENDPOINT
            val body = HttpUtils.postJson(endpoint, SenderWireJson.encode(request)).getOrElse { error ->
                SLog.e(TAG, "WxPusher request failed: ${error.javaClass.simpleName}")
                throw IllegalStateException("WxPusher 请求失败: ${error.message}", error)
            }
            val result = SenderWireJson.decodeOrNull<WxpusherResult>(body)
            if (result?.code != SUCCESS_CODE) {
                SLog.e(TAG, "WxPusher send failed: code=${result?.code}")
                throw IllegalStateException("WxPusher 返回失败: code=${result?.code}")
            }
            SLog.i(TAG, "WxPusher send success")
        }
    }

    private fun csv(value: String): List<String> = value.split(',', '\n', ';').map(String::trim).filter(String::isNotEmpty)
}
