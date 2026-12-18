package com.gestaobem.hy300remote

const val BRIDGE_PORT = 18770
const val BRIDGE_LOOPBACK_URL = "http://127.0.0.1:$BRIDGE_PORT"
const val BRIDGE_START_RETRY_MS = 5_000L
const val HY300_REMOTO_WORKDIR = "/data/data/com.termux/files/home/Projetos/produtos/hy300-remoto"

private const val TERMUX_BIN = "/data/data/com.termux/files/usr/bin"

data class BridgeLaunch(
  val path: String,
  val arguments: List<String>,
  val workdir: String,
)

fun bridgeLaunch(workdir: String = HY300_REMOTO_WORKDIR): BridgeLaunch {
  val healthy = "$TERMUX_BIN/curl -fsS -m 1 $BRIDGE_LOOPBACK_URL/ >/dev/null 2>&1"
  val start = "$TERMUX_BIN/node $workdir/scripts/remoto-web/start.mjs --bind 127.0.0.1 --port $BRIDGE_PORT"
  val script = "if $healthy; then exit 0; fi; setsid $start </dev/null >/dev/null 2>&1 &"
  return BridgeLaunch("$TERMUX_BIN/bash", listOf("-c", script), workdir)
}

class BridgeStartGate(
  private val retryMs: Long = BRIDGE_START_RETRY_MS,
) {
  private var lastAttemptMs: Long? = null

  fun allow(nowMs: Long): Boolean {
    val last = lastAttemptMs
    if (last != null && nowMs - last < retryMs) return false
    lastAttemptMs = nowMs
    return true
  }
}
