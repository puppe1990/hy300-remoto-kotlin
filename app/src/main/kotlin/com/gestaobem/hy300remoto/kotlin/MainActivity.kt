package com.gestaobem.hy300remoto.kotlin

import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Outline
import android.graphics.SurfaceTexture
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.TextureView
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import com.gestaobem.hy300remote.AudioStreamClient
import com.gestaobem.hy300remote.BRIDGE_LOOPBACK_URL
import com.gestaobem.hy300remote.BRIDGE_START_RETRY_MS
import com.gestaobem.hy300remote.BridgeClient
import com.gestaobem.hy300remote.HostParse
import com.gestaobem.hy300remote.HttpBridgeTransport
import com.gestaobem.hy300remote.HttpStreamTransport
import com.gestaobem.hy300remote.LayoutBox
import com.gestaobem.hy300remote.MOUSE_COALESCE_MS
import com.gestaobem.hy300remote.MouseAction
import com.gestaobem.hy300remote.MouseEvent
import com.gestaobem.hy300remote.PreviewStreamClient
import com.gestaobem.hy300remote.RemoteIntent
import com.gestaobem.hy300remote.RemoteState
import com.gestaobem.hy300remote.RetryGate
import com.gestaobem.hy300remote.StatusKind
import com.gestaobem.hy300remote.bridgeErrorText
import com.gestaobem.hy300remote.clampVolume
import com.gestaobem.hy300remote.intentForPad
import com.gestaobem.hy300remote.parseHost
import com.gestaobem.hy300remote.shouldSkipDuplicateMove
import java.util.concurrent.Executors
import kotlin.math.roundToInt

private const val VOLUME_COALESCE_MS = 50L
private const val DISCOVERY_RETRY_MS = 5_000L
private const val REQUEST_RUN_COMMAND = 1

class MainActivity : Activity() {
  private lateinit var view: RemoteView
  private lateinit var previewVideo: TextureView
  private lateinit var preview: PreviewCoordinator
  private lateinit var sound: SoundCoordinator
  private val bridge = BridgeClient(BRIDGE_LOOPBACK_URL, HttpBridgeTransport())
  private val streamTransport = HttpStreamTransport()
  private val streamClient = PreviewStreamClient(BRIDGE_LOOPBACK_URL, streamTransport)
  private val audioClient = AudioStreamClient(BRIDGE_LOOPBACK_URL, streamTransport)
  private val bridgeLauncher = BridgeLauncher(this)
  private val startGate = RetryGate(BRIDGE_START_RETRY_MS)
  private val commandExecutor = Executors.newSingleThreadExecutor()
  private val previewExecutor = Executors.newSingleThreadExecutor()
  private val mainHandler = Handler(Looper.getMainLooper())
  private var state = RemoteState()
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

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.statusBarColor = BG
    window.navigationBarColor = BG
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    previewVideo = createPreviewVideo()
    view =
      RemoteView(this).apply {
        state = this@MainActivity.state
        onButton = ::handleButton
        onTap = ::handleTap
        onMouse = ::queueMouse
        onVolumeIndex = ::queueVolume
        onVolumeCommit = ::commitVolume
        onHostClick = ::openHostDialog
        onPreviewViewport = ::placePreviewVideo
      }
    preview =
      PreviewCoordinator(
        bridge = bridge,
        streamClient = streamClient,
        commandExecutor = commandExecutor,
        previewExecutor = previewExecutor,
        mainHandler = mainHandler,
        isLiveVideo = { state.liveVideo },
        isPreviewOn = { state.previewOn },
        mutate = ::mutate,
        onBitmap = { bitmap -> view.previewBitmap = bitmap },
        onBridgeTrouble = ::handleBridgeTrouble,
      )
    sound =
      SoundCoordinator(
        streamClient = audioClient,
        mainHandler = mainHandler,
        isSoundOn = { state.soundOn },
        onError = ::postError,
      )
    val root = FrameLayout(this).apply { setBackgroundColor(BG) }
    root.addView(previewVideo, FrameLayout.LayoutParams(1, 1))
    root.addView(
      view,
      FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
    )
    setContentView(root)
    requestBridgePermissionIfNeeded()
    boot()
  }

  private fun createPreviewVideo(): TextureView =
    TextureView(this).apply {
      val radius = PREVIEW_RADIUS * resources.displayMetrics.density
      outlineProvider =
        object : ViewOutlineProvider() {
          override fun getOutline(
            view: View,
            outline: Outline,
          ) {
            outline.setRoundRect(0, 0, view.width, view.height, radius)
          }
        }
      clipToOutline = true
      surfaceTextureListener =
        object : TextureView.SurfaceTextureListener {
          override fun onSurfaceTextureAvailable(
            surface: SurfaceTexture,
            width: Int,
            height: Int,
          ) {
            preview.onSurfaceAvailable(surface)
          }

          override fun onSurfaceTextureSizeChanged(
            surface: SurfaceTexture,
            width: Int,
            height: Int,
          ) {}

          override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
            preview.onSurfaceDestroyed()
            return true
          }

          override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
        }
    }

  private fun placePreviewVideo(box: LayoutBox) {
    val density = resources.displayMetrics.density
    val widthPx = (box.width * density).roundToInt().coerceAtLeast(1)
    val heightPx = (box.height * density).roundToInt().coerceAtLeast(1)
    val params = previewVideo.layoutParams as FrameLayout.LayoutParams
    if (params.width != widthPx || params.height != heightPx) {
      params.width = widthPx
      params.height = heightPx
      previewVideo.layoutParams = params
    }
    previewVideo.translationX = box.left * density
    previewVideo.translationY = box.top * density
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
    preview.onResume()
    sound.onResume()
  }

  override fun onPause() {
    sound.onPause()
    preview.onPause()
    super.onPause()
  }

  override fun onDestroy() {
    mainHandler.removeCallbacksAndMessages(null)
    sound.onPause()
    preview.onPause()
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
        mainHandler.post {
          preview.onBridgeReady()
          sound.onBridgeReady()
        }
      } catch (err: Exception) {
        postError(err)
      } finally {
        mainHandler.post { discoveryInFlight = false }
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
          preview.onBridgeReady()
          sound.onBridgeReady()
        }
      } catch (err: Exception) {
        mainHandler.post {
          discoveryInFlight = false
          mutate { it.withStatus(StatusKind.ERROR, bridgeErrorText(err)) }
        }
      }
    }
  }

  private fun handleBridgeTrouble() {
    tryStartBridge()
    requestDiscovery()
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
      "preview_toggle" -> togglePreview()
      "sound_toggle" -> toggleSound()
      "save" -> openHostDialog()
      else -> dispatchIntent(intentForPad(id) ?: return)
    }
  }

  private fun togglePreview() {
    mutate { it.togglePreview() }
    if (state.previewOn) preview.onPreviewEnabled() else preview.onPreviewDisabled()
  }

  private fun toggleSound() {
    mutate { it.toggleSound() }
    if (state.soundOn) sound.onSoundEnabled() else sound.onSoundDisabled()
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
            mainHandler.post { preview.restart() }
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
    val detail = bridgeErrorText(err)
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
}
