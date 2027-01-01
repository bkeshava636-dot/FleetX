package com.college.bustracker.util

/**
 * Lightweight thread-safe circuit breaker for external HTTP endpoints (OSRM, GitHub updates).
 * After [failureThreshold] consecutive failures, opens the circuit for [cooldownMs] so slow or
 * unreachable hosts fail fast to fallback paths without stalling UI or ETA pipelines.
 */
class NetworkCircuitBreaker(
    private val failureThreshold: Int = 3,
    private val cooldownMs: Long = 60_000L,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    @Volatile
    private var consecutiveFailures = 0

    @Volatile
    private var openUntilMs = 0L

    @Synchronized
    fun allowRequest(): Boolean {
        val now = clock()
        if (now < openUntilMs) {
            return false
        }
        return true
    }

    @Synchronized
    fun recordSuccess() {
        consecutiveFailures = 0
        openUntilMs = 0L
    }

    @Synchronized
    fun recordFailure() {
        consecutiveFailures++
        if (consecutiveFailures >= failureThreshold) {
            openUntilMs = clock() + cooldownMs
        }
    }

    @Synchronized
    fun isOpen(): Boolean = clock() < openUntilMs

    @Synchronized
    fun reset() {
        consecutiveFailures = 0
        openUntilMs = 0L
    }
}
