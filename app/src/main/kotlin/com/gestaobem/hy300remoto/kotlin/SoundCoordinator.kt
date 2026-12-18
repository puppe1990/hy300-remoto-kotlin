package com.gestaobem.hy300remoto.kotlin

import android.os.Handler
import android.os.SystemClock
import com.gestaobem.hy300remote.AudioStreamClient
import com.gestaobem.hy300remote.RetryGate
import com.gestaobem.hy300remote.STREAM_RETRY_MS

class SoundCoordinator(
  private val streamClient: AudioStreamClient,
  private val mainHandler: Handler,
  private val isSoundOn: () -> Boolean,
  private val onError: (Exception) -> Unit,
) {
  private val gate = RetryGate(STREAM_RETRY_MS)
  private var running = false
  private var player: AudioStreamPlayer? = null
  private var retryScheduled = false

  private val retryTick =
    Runnable {
      retryScheduled = false
      ensurePlayer(force = false)
    }

  fun onResume() {
    running = true
    gate.reset()
    ensurePlayer(force = true)
  }

  fun onPause() {
    running = false
    cancelRetry()
    stopPlayer()
  }

  fun onSoundEnabled() {
    gate.reset()
    ensurePlayer(force = true)
  }

  fun onSoundDisabled() {
    cancelRetry()
    stopPlayer()
  }

  fun onBridgeReady() {
    if (!running || !isSoundOn()) return
    gate.reset()
    ensurePlayer(force = true)
  }

  private fun ensurePlayer(force: Boolean) {
    if (!running || !isSoundOn() || player != null) return
    val allowed = gate.allow(SystemClock.elapsedRealtime())
    if (!force && !allowed) {
      scheduleRetry()
      return
    }
    lateinit var next: AudioStreamPlayer
    next = AudioStreamPlayer(streamClient) { err -> mainHandler.post { playerEnded(next, err) } }
    player = next
    next.start()
  }

  private fun scheduleRetry() {
    if (retryScheduled || !running || !isSoundOn()) return
    retryScheduled = true
    mainHandler.postDelayed(retryTick, STREAM_RETRY_MS)
  }

  private fun cancelRetry() {
    if (!retryScheduled) return
    retryScheduled = false
    mainHandler.removeCallbacks(retryTick)
  }

  private fun playerEnded(
    which: AudioStreamPlayer,
    err: Exception?,
  ) {
    if (player !== which) return
    player = null
    if (err != null) onError(err)
    if (running && isSoundOn()) scheduleRetry()
  }

  private fun stopPlayer() {
    val current = player
    player = null
    current?.stop()
  }
}
