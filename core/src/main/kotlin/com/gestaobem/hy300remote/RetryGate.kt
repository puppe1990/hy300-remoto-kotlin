package com.gestaobem.hy300remote

const val BRIDGE_START_RETRY_MS = 5_000L

class RetryGate(
  private val retryMs: Long,
) {
  private var lastAttemptMs: Long? = null

  fun allow(nowMs: Long): Boolean {
    val last = lastAttemptMs
    if (last != null && nowMs - last < retryMs) return false
    lastAttemptMs = nowMs
    return true
  }

  fun reset() {
    lastAttemptMs = null
  }
}
