package io.github.magisk317.forward.sender

import io.github.magisk317.forward.sender.result.WxpusherResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class WxpusherDeliveryTest {

    @Test
    fun deliveryTargets_standardArray_isDecoded() {
        val body = """
            {"code":1000,"msg":"处理成功","data":[
              {"uid":"UID_1","code":1000,"status":"创建发送任务成功"},
              {"topicId":9,"code":1001,"status":"主题不存在"}
            ]}
        """.trimIndent()
        val result = SenderWireJson.decode<WxpusherResult>(body)
        val targets = WxpusherUtils.deliveryTargets(result.data)
        assertEquals(2, targets.size)
        assertEquals(listOf(targets[1]), WxpusherUtils.failedDeliveries(targets))
        assertEquals("topic:9=1001(主题不存在)", WxpusherUtils.describeDeliveries(listOf(targets[1])))
    }

    @Test
    fun deliveryTargets_simpleScalar_returnsEmpty() {
        val result = SenderWireJson.decode<WxpusherResult>("""{"code":1000,"msg":"成功","data":true}""")
        assertEquals(emptyList<Any>(), WxpusherUtils.deliveryTargets(result.data))
    }

    @Test
    fun deliveryTargets_missingData_returnsEmpty() {
        val result = SenderWireJson.decode<WxpusherResult>("""{"code":1000,"msg":"ok"}""")
        assertEquals(emptyList<Any>(), WxpusherUtils.deliveryTargets(result.data))
    }
}
