package io.github.magisk317.forward.sender

internal class WechatClawBotRateLimiter(
    private val limit: Int,
    private val windowMs: Long,
) {
    private val lock = Any()
    private val reservations = mutableMapOf<String, MutableList<Long>>()

    fun reserve(key: String, nowMs: Long): Long = synchronized(lock) {
        val timestamps = reservations.getOrPut(key) { mutableListOf() }
        timestamps.removeAll { nowMs - it >= windowMs }
        if (timestamps.size < limit) {
            timestamps += nowMs
            0L
        } else {
            (windowMs - (nowMs - timestamps.first())).coerceAtLeast(1L)
        }
    }
}
