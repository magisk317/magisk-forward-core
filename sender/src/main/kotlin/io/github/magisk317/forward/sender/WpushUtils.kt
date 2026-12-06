package io.github.magisk317.forward.sender

import io.github.magisk317.forward.engine.model.MsgInfo
import io.github.magisk317.forward.net.HttpUtils
import io.github.magisk317.forward.sender.config.WpushSetting
import io.github.magisk317.forward.sender.result.WpushResult
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object WpushUtils {
    private const val TAG = "WpushUtils"
    private const val ENDPOINT = "https://api.wpush.cn/api/v1/send"

    suspend fun sendMsg(setting: WpushSetting, msgInfo: MsgInfo) {
        SenderTelemetry.trace(senderType = "wpush", stage = "wpush_send") {
            require(setting.apiKey.isNotBlank()) { "WPUSH API Key 不能为空" }
            val request = buildJsonObject {
                put("apikey", setting.apiKey.trim())
                put("title", SenderTemplateRenderer.renderTitle(setting.titleTemplate, msgInfo))
                put("content", msgInfo.content)
                put("channel", setting.channel.trim().ifBlank { "wechat" })
                if (setting.topicCode.isNotBlank()) put("topic_code", setting.topicCode.trim())
            }
            val body = HttpUtils.postJson(ENDPOINT, SenderWireJson.encode(request)).getOrElse { error ->
                SLog.e(TAG, "WPUSH request failed: ${error.javaClass.simpleName}")
                throw IllegalStateException("WPUSH 请求失败: ${error.message}", error)
            }
            val result = SenderWireJson.decodeOrNull<WpushResult>(body)
            if (result?.code != 0L) {
                SLog.e(TAG, "WPUSH send failed: code=${result?.code}")
                throw IllegalStateException("WPUSH 返回失败: code=${result?.code}")
            }
            SLog.i(TAG, "WPUSH send success")
        }
    }
}
