package com.gestaobem.hy300remoto.kotlin

import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Base64
import android.view.WindowManager
import com.gestaobem.hy300remote.BRIDGE_LOOPBACK_URL
import com.gestaobem.hy300remote.BridgeClient
import com.gestaobem.hy300remote.BridgeError
import com.gestaobem.hy300remote.BridgeStartGate
import com.gestaobem.hy300remote.HostParse
import com.gestaobem.hy300remote.HttpBridgeTransport
import com.gestaobem.hy300remote.InFlightLock
import com.gestaobem.hy300remote.MOUSE_COALESCE_MS
import com.gestaobem.hy300remote.MouseAction
import com.gestaobem.hy300remote.MouseEvent
import com.gestaobem.hy300remote.PREVIEW_INTERVAL_MS
import com.gestaobem.hy300remote.PreviewFrame
import com.gestaobem.hy300remote.RemoteIntent
import com.gestaobem.hy300remote.RemoteState
import com.gestaobem.hy300remote.StatusKind
import com.gestaobem.hy300remote.clampVolume
import com.gestaobem.hy300remote.dataUrlPayload
import com.gestaobem.hy300remote.intentForPad
import com.gestaobem.hy300remote.parseHost
import com.gestaobem.hy300remote.shouldSkipDuplicateMove
import java.util.concurrent.Executors

private const val VOLUME_COALESCE_MS = 50L
private const val DISCOVERY_RETRY_MS = 5_000L
private const val REQUEST_RUN_COMMAND = 1

class MainActivity : Activity() {
  private lateinit var view: RemoteView
  private val bridge = BridgeClient(BRIDGE_LOOPBACK_URL, HttpBridgeTransport())
  private val bridgeLauncher = BridgeLauncher(this)
  private val startGate = BridgeStartGate()
  private val commandExecutor = Executors.newSingleThreadExecutor()
  private val previewExecutor = Executors.newSingleThreadExecutor()
  private val mainHandler = Handler(Looper.getMainLooper())
  private val previewLock = InFlightLock()
  private var state = RemoteState()
  private var previewLoopRunning = false
  private var lastSentMouse: MouseEvent? = null
  private var pendingMove: MouseEvent? = null
  private var mouseTimerScheduled = false
  private var lastSentVolume: Int? = null
  private var pendingVolume: Int? = null
  private var volumeTimerScheduled = false
  private var discoveryInFlight = false
  private var lastDiscoveryAttemptMs = 0L

  private val mouseFlush = Runnable { flushMouseMove() }
  private val volumeFlush = Runnable { flushVolume() }
  private val previewLoop =
    object : Runnable {
      override fun run() {
        refreshPreview()
        if (previewLoopRunning) mainHandler.postDelayed(this, PREVIEW_INTERVAL_MS)
      }
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.statusBarColor = BG
    window.navigationBarColor = BG
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    view =
      RemoteView(this).apply {
        state = this@MainActivity.state
        onButton = ::handleButton
        onTap = ::handleTap
        onMouse = ::queueMouse
        onVolumeIndex = ::queueVolume
        onVolumeCommit = ::commitVolume
        onHostClick = ::openHostDialog
      }
    setContentView(view)
    requestBridgePermissionIfNeeded()
    boot()
  }

  override fun onRequestPermissionsResult(
    requestCode: Int,
    permissions: Array<out String>,
    grantResults: IntArray,
  ) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    if (requestCode != REQUEST_RUN_COMMAND) return
    if (grantResults.firstOrNull() != PackageManager.PERMISSION_GRANTED) return
    tryStartBridge()
  }

  override fun onResume() {
    super.onResume()
    previewLoopRunning = true
    mainHandler.removeCallbacks(previewLoop)
    mainHandler.postDelayed(previewLoop, PREVIEW_INTERVAL_MS)
  }

  override fun onPause() {
    previewLoopRunning = false
    mainHandler.removeCallbacks(previewLoop)
    super.onPause()
  }

  override fun onDestroy() {
    mainHandler.removeCallbacksAndMessages(null)
    commandExecutor.shutdownNow()
    previewExecutor.shutdownNow()
    super.onDestroy()
  }

  private fun boot() {
    mutate { it.withStatus(StatusKind.CONNECTING) }
    lastDiscoveryAttemptMs = System.currentTimeMillis()
    discoveryInFlight = true
    commandExecutor.execute {
      try {
        val host = bridge.discoverHost()
        mainHandler.post { mutate { it.withHost(host).withStatus(StatusKind.CONNECTING) } }
        bridge.connectHost()
        val brightness = runCatching { bridge.getBrightness() }.getOrNull()
        if (brightness != null) mainHandler.post { mutate { it.withBrightness(brightness) } }
        val volume = runCatching { bridge.getVolume() }.getOrNull()
        if (volume != null) {
          mainHandler.post {
            lastSentVolume = volume
            mutate { it.withVolume(volume) }
          }
        }
        mainHandler.post { refreshPreview() }
      } catch (err: Exception) {
        postError(err)
      } finally {
        mainHandler.post { discoveryInFlight = false }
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
        val gotFrame = frame
        if (gotFrame != null) {
          mutate { it.withFrame(gotFrame) }
          if (bitmap != null) view.previewBitmap = bitmap
        } else if (failure != null) {
          mutate { it.withStatus(StatusKind.ERROR, errorText(failure)) }
          tryStartBridge()
          requestDiscovery()
        }
        previewLock.release()
      }
    }
  }

  private fun requestDiscovery() {
    val now = System.currentTimeMillis()
    if (discoveryInFlight) return
    if (now - lastDiscoveryAttemptMs < DISCOVERY_RETRY_MS) return
    discoveryInFlight = true
    lastDiscoveryAttemptMs = now
    commandExecutor.execute {
      try {
        val host = bridge.discoverHost()
        mainHandler.post {
          discoveryInFlight = false
          mutate { it.withHost(host).withStatus(StatusKind.CONNECTING) }
          refreshPreview()
        }
      } catch (err: Exception) {
        mainHandler.post {
          discoveryInFlight = false
          mutate { it.withStatus(StatusKind.ERROR, errorText(err)) }
        }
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

  private fun handleTap(
    x: Int,
    y: Int,
  ) {
    runCommand { it.sendTap(x, y) }
  }

  private fun handleButton(id: String) {
    when (id) {
      "mouse_toggle" -> mutate { it.toggleMouse() }
      "save" -> openHostDialog()
      else -> dispatchIntent(intentForPad(id) ?: return)
    }
  }

  private fun dispatchIntent(intent: RemoteIntent) {
    when (intent) {
      is RemoteIntent.Key -> runCommand { it.sendKey(intent.code) }
      RemoteIntent.Home -> runCommand { it.sendHome() }
      is RemoteIntent.VolumeAdj -> adjustVolume(intent.adj)
      is RemoteIntent.BrightnessDelta ->
        runIntCommand({ it.nudgeBrightness(intent.delta) }) { current, value ->
          current.withBrightness(value)
        }
      is RemoteIntent.Lamp -> setLamp(intent.on)
      RemoteIntent.TogglePower -> togglePower()
    }
  }

  private fun adjustVolume(adj: String) {
    commandExecutor.execute {
      try {
        bridge.sendVolume(adj)
        val value = bridge.getVolume()
        mainHandler.post {
          lastSentVolume = value
          mutate { it.withVolume(value) }
        }
      } catch (err: Exception) {
        postError(err)
      }
    }
  }

  private fun setLamp(on: Boolean) {
    commandExecutor.execute {
      try {
        val result = bridge.setLamp(on)
        mainHandler.post { mutate { it.withStatus(if (result) StatusKind.CONNECTED else StatusKind.OFF) } }
      } catch (err: Exception) {
        postError(err)
      }
    }
  }

  private fun togglePower() {
    commandExecutor.execute {
      try {
        val next = bridge.togglePower()
        mainHandler.post { mutate { it.withStatus(if (next == "off") StatusKind.OFF else StatusKind.CONNECTED) } }
      } catch (err: Exception) {
        postError(err)
      }
    }
  }

  private fun runCommand(command: (BridgeClient) -> Unit) {
    commandExecutor.execute {
      try {
        command(bridge)
      } catch (err: Exception) {
        postError(err)
      }
    }
  }

  private fun runIntCommand(
    call: (BridgeClient) -> Int,
    apply: (RemoteState, Int) -> RemoteState,
  ) {
    commandExecutor.execute {
      try {
        val value = call(bridge)
        mainHandler.post { mutate { apply(it, value) } }
      } catch (err: Exception) {
        postError(err)
      }
    }
  }

  private fun queueMouse(event: MouseEvent) {
    when (event.action) {
      MouseAction.MOVE -> queueMouseMove(event)
      MouseAction.DOWN -> {
        cancelMouseTimer()
        pendingMove = null
        dispatchMouse(event)
      }
      MouseAction.UP -> flushPendingMoveThenUp(event)
    }
  }

  private fun queueMouseMove(next: MouseEvent) {
    if (shouldSkipDuplicateMove(lastSentMouse, next) && pendingMove == null) return
    pendingMove = next
    if (!mouseTimerScheduled) {
      mouseTimerScheduled = true
      mainHandler.postDelayed(mouseFlush, MOUSE_COALESCE_MS)
    }
  }

  private fun cancelMouseTimer() {
    if (!mouseTimerScheduled) return
    mainHandler.removeCallbacks(mouseFlush)
    mouseTimerScheduled = false
  }

  private fun flushPendingMoveThenUp(up: MouseEvent) {
    cancelMouseTimer()
    val move = pendingMove
    pendingMove = null
    if (move != null && !shouldSkipDuplicateMove(lastSentMouse, move)) dispatchMouse(move)
    dispatchMouse(up)
  }

  private fun flushMouseMove() {
    mouseTimerScheduled = false
    val move = pendingMove ?: return
    pendingMove = null
    if (shouldSkipDuplicateMove(lastSentMouse, move)) return
    dispatchMouse(move)
  }

  private fun dispatchMouse(event: MouseEvent) {
    lastSentMouse = event
    runCommand { it.sendMouse(event.action, event.x, event.y) }
  }

  private fun queueVolume(index: Int) {
    val clamped = clampVolume(index)
    mutate { it.withVolume(clamped) }
    pendingVolume = clamped
    if (!volumeTimerScheduled) {
      volumeTimerScheduled = true
      mainHandler.postDelayed(volumeFlush, VOLUME_COALESCE_MS)
    }
  }

  private fun commitVolume(index: Int) {
    val clamped = clampVolume(index)
    cancelVolumeTimer()
    pendingVolume = null
    mutate { it.withVolume(clamped) }
    sendVolumeIndex(clamped)
  }

  private fun flushVolume() {
    volumeTimerScheduled = false
    val index = pendingVolume ?: return
    pendingVolume = null
    sendVolumeIndex(index)
  }

  private fun cancelVolumeTimer() {
    if (!volumeTimerScheduled) return
    mainHandler.removeCallbacks(volumeFlush)
    volumeTimerScheduled = false
  }

  private fun sendVolumeIndex(index: Int) {
    if (index == lastSentVolume) return
    commandExecutor.execute {
      try {
        val next = bridge.setVolume(index)
        mainHandler.post {
          lastSentVolume = next
          mutate { it.withVolume(next) }
        }
      } catch (err: Exception) {
        postError(err)
      }
    }
  }

  private fun openHostDialog() {
    HostDialog(this, state.host, ::saveHostDraft).show()
  }

  private fun saveHostDraft(raw: String): String? =
    when (val parsed = parseHost(raw)) {
      is HostParse.Invalid -> parsed.error
      is HostParse.Valid -> {
        commandExecutor.execute {
          try {
            val saved = bridge.setHost(parsed.host)
            mainHandler.post { mutate { it.withHost(saved).withStatus(StatusKind.CONNECTING) } }
            bridge.connectHost()
            mainHandler.post { refreshPreview() }
          } catch (err: Exception) {
            postError(err)
          }
        }
        null
      }
    }

  private fun mutate(transform: (RemoteState) -> RemoteState) {
    state = transform(state)
    view.state = state
  }

  private fun postError(err: Exception) {
    val detail = errorText(err)
    mainHandler.post {
      mutate { it.withStatus(StatusKind.ERROR, detail) }
      tryStartBridge()
    }
  }

  private fun tryStartBridge() {
    if (!bridgeLauncher.canLaunch()) return
    if (!startGate.allow(SystemClock.elapsedRealtime())) return
    if (bridgeLauncher.launch()) kickDiscovery()
  }

  private fun kickDiscovery() {
    lastDiscoveryAttemptMs = 0L
    requestDiscovery()
  }

  private fun requestBridgePermissionIfNeeded() {
    if (checkSelfPermission(TERMUX_RUN_COMMAND_PERMISSION) == PackageManager.PERMISSION_GRANTED) return
    if (!bridgeLauncher.termuxInstalled()) return
    requestPermissions(arrayOf(TERMUX_RUN_COMMAND_PERMISSION), REQUEST_RUN_COMMAND)
  }

  private fun errorText(err: Exception): String =
    (err as? BridgeError)?.message ?: err.message ?: err.javaClass.simpleName
}
