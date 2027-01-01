package com.college.bustracker.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkCircuitBreakerTest {

    @Test
    fun opensAfterThresholdAndClosesAfterCooldown() {
        var now = 1_000L
        val breaker = NetworkCircuitBreaker(
            failureThreshold = 3,
            cooldownMs = 10_000L,
            clock = { now }
        )

        assertTrue(breaker.allowRequest())
        breaker.recordFailure()
        assertTrue(breaker.allowRequest())
        breaker.recordFailure()
        assertTrue(breaker.allowRequest())

        // 3rd failure opens circuit
        breaker.recordFailure()
        assertTrue(breaker.isOpen())
        assertFalse(breaker.allowRequest())

        // Before cooldown expires, still blocked
        now += 5_000L
        assertFalse(breaker.allowRequest())

        // After cooldown expires, allows again
        now += 5_001L
        assertTrue(breaker.allowRequest())

        // Success resets consecutive failures
        breaker.recordSuccess()
        assertFalse(breaker.isOpen())
        breaker.recordFailure()
        assertFalse(breaker.isOpen())
    }
}
