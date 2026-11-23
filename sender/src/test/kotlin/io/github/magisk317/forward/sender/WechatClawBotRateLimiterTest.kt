package io.github.magisk317.forward.sender

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class WechatClawBotRateLimiterTest {
    @Test
    fun concurrentReservationsNeverExceedWindowLimit() {
        val limiter = WechatClawBotRateLimiter(limit = 7, windowMs = 300_000L)
        val ready = CountDownLatch(20)
        val start = CountDownLatch(1)
        val granted = AtomicInteger()
        val pool = Executors.newFixedThreadPool(20)
        try {
            repeat(20) {
                pool.submit {
                    ready.countDown()
                    start.await()
                    if (limiter.reserve("token", nowMs = 10L) == 0L) granted.incrementAndGet()
                }
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            start.countDown()
            pool.shutdown()
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS))
            assertEquals(7, granted.get())
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun releasesReservationAfterWindowExpires() {
        val limiter = WechatClawBotRateLimiter(limit = 1, windowMs = 100L)

        assertEquals(0L, limiter.reserve("token", nowMs = 10L))
        assertTrue(limiter.reserve("token", nowMs = 20L) > 0L)
        assertEquals(0L, limiter.reserve("token", nowMs = 110L))
    }
}
