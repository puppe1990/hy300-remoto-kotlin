package com.gestaobem.hy300remoto.kotlin

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.os.Handler
import android.os.SystemClock
import android.util.Base64
import android.view.Surface
import com.gestaobem.hy300remote.BridgeClient
import com.gestaobem.hy300remote.InFlightLock
import com.gestaobem.hy300remote.POWER_POLL_MS
import com.gestaobem.hy300remote.PREVIEW_INTERVAL_MS
import com.gestaobem.hy300remote.PreviewFrame
import com.gestaobem.hy300remote.PreviewStreamClient
import com.gestaobem.hy300remote.RemoteState
import com.gestaobem.hy300remote.RetryGate
import com.gestaobem.hy300remote.STREAM_DEFAULT_HEIGHT
import com.gestaobem.hy300remote.STREAM_DEFAULT_WIDTH
import com.gestaobem.hy300remote.STREAM_RETRY_MS
import com.gestaobem.hy300remote.StatusKind
import com.gestaobem.hy300remote.bridgeErrorText
import com.gestaobem.hy300remote.dataUrlPayload
import java.util.concurrent.Executor

class PreviewCoordinator(
  private val bridge: BridgeClient,
  private val streamClient: PreviewStreamClient,
  private val commandExecutor: Executor,
  private val previewExecutor: Executor,
  private val mainHandler: Handler,
  private val isLiveVideo: () -> Boolean,
  private val isPreviewOn: () -> Boolean,
  private val mutate: ((RemoteState) -> RemoteState) -> Unit,
  private val onBitmap: (Bitmap) -> Unit,
  private val onBridgeTrouble: () -> Unit,
) {
  private val previewLock = InFlightLock()
  private val streamGate = RetryGate(STREAM_RETRY_MS)
  private var running = false
  private var player: PreviewStreamPlayer? = null
  private var surfaceTexture: SurfaceTexture? = null
  private var lastPowerPollMs = 0L
  private var powerPollInFlight = false

  private val tickLoop =
    object : Runnable {
      override fun run() {
        tick()
        if (running) mainHandler.postDelayed(this, PREVIEW_INTERVAL_MS)
      }
    }

  fun onResume() {
    running = true
    mainHandler.removeCallbacks(tickLoop)
    mainHandler.postDelayed(tickLoop, PREVIEW_INTERVAL_MS)
    retryStream(force = true)
  }

  fun onPause() {
    running = false
    mainHandler.removeCallbacks(tickLoop)
    stopStream()
  }

  fun onSurfaceAvailable(texture: SurfaceTexture) {
    texture.setDefaultBufferSize(STREAM_DEFAULT_WIDTH, STREAM_DEFAULT_HEIGHT)
    surfaceTexture = texture
    retryStream(force = true)
  }

  fun onSurfaceDestroyed() {
    surfaceTexture = null
    stopStream()
  }

  fun onBridgeReady() {
    streamGate.reset()
    if (!running) return
    retryStream(force = true)
  }

  fun restart() {
    stopStream()
    streamGate.reset()
    retryStream(force = true)
  }

  fun onPreviewDisabled() {
    stopStream()
  }

  fun onPreviewEnabled() {
    streamGate.reset()
    if (!running) return
    retryStream(force = true)
  }

  private fun tick() {
    if (!isPreviewOn()) return
    if (isLiveVideo()) {
      pollPower()
    } else if (player == null) {
      refreshPreview()
      retryStream(force = false)
    }
  }

  private fun retryStream(force: Boolean) {
    if (!running || !isPreviewOn() || player != null) return
    val texture = surfaceTexture ?: return
    val allowed = streamGate.allow(SystemClock.elapsedRealtime())
    if (!force && !allowed) return
    lateinit var next: PreviewStreamPlayer
    next =
      PreviewStreamPlayer(
        client = streamClient,
        surface = Surface(texture),
        onFirstFrame = { mainHandler.post { streamStarted(next) } },
        onFinished = { err -> mainHandler.post { streamEnded(next, err) } },
      )
    player = next
    next.start()
  }

  private fun stopStream() {
    val current = player
    player = null
    current?.stop()
    if (isLiveVideo()) mutate { it.withLiveVideo(false) }
  }

  private fun streamStarted(which: PreviewStreamPlayer) {
    if (player !== which) return
    lastPowerPollMs = 0L
    mutate { it.withLiveVideo(true).withStatus(StatusKind.CONNECTED) }
  }

  private fun streamEnded(
    which: PreviewStreamPlayer,
    err: Exception?,
  ) {
    if (player !== which) return
    player = null
    if (isLiveVideo()) mutate { it.withLiveVideo(false) }
    if (err != null) onBridgeTrouble()
    if (running) refreshPreview()
  }

  private fun pollPower() {
    val now = SystemClock.elapsedRealtime()
    if (powerPollInFlight || now - lastPowerPollMs < POWER_POLL_MS) return
    lastPowerPollMs = now
    powerPollInFlight = true
    commandExecutor.execute {
      val power = runCatching { bridge.getPower() }.getOrNull()
      mainHandler.post {
        powerPollInFlight = false
        if (power != null && isLiveVideo()) {
          mutate { it.withStatus(if (power == "off") StatusKind.OFF else StatusKind.CONNECTED) }
        }
      }
    }
  }

  private fun refreshPreview() {
    if (!previewLock.tryAcquire()) return
    previewExecutor.execute {
      var frame: PreviewFrame? = null
      var bitmap: Bitmap? = null
      var failure: Exception? = null
      try {
        val fetched = bridge.previewFrame()
        frame = fetched
        bitmap = decodeFrameBitmap(fetched.dataUrl)
      } catch (err: Exception) {
        failure = err
      }
      mainHandler.post {
        if (isPreviewOn() && !isLiveVideo()) {
          val gotFrame = frame
          if (gotFrame != null) {
            mutate { it.withFrame(gotFrame) }
            if (bitmap != null) onBitmap(bitmap)
          } else if (failure != null) {
            mutate { it.withStatus(StatusKind.ERROR, bridgeErrorText(failure)) }
            onBridgeTrouble()
          }
        }
        previewLock.release()
      }
    }
  }

  private fun decodeFrameBitmap(dataUrl: String): Bitmap? {
    val payload = dataUrlPayload(dataUrl) ?: return null
    return try {
      val bytes = Base64.decode(payload, Base64.DEFAULT)
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
      null
    }
  }
}
