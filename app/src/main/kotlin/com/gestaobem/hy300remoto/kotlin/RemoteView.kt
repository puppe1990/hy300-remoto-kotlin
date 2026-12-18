package com.gestaobem.hy300remoto.kotlin

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import com.gestaobem.hy300remote.LayoutBox
import com.gestaobem.hy300remote.MouseAction
import com.gestaobem.hy300remote.MouseEvent
import com.gestaobem.hy300remote.PixelPoint
import com.gestaobem.hy300remote.PreviewBox
import com.gestaobem.hy300remote.RemoteLayout
import com.gestaobem.hy300remote.RemoteState
import com.gestaobem.hy300remote.computeRemoteLayout
import com.gestaobem.hy300remote.mapTap
import com.gestaobem.hy300remote.previewPointerIsPrimary
import com.gestaobem.hy300remote.previewViewport
import com.gestaobem.hy300remote.volumeIndexAtX

class RemoteView(
  context: Context,
) : View(context) {
  var state: RemoteState = RemoteState()
    set(value) {
      val previousMouse = field.mouseOn
      val previousPreview = field.previewOn
      field = value
      if (previousMouse && !value.mouseOn) exitMouseGesture()
      if (previousPreview && !value.previewOn) exitMouseGesture()
      invalidate()
    }

  var previewBitmap: Bitmap? = null
    set(value) {
      field = value
      invalidate()
    }

  var onButton: (String) -> Unit = {}
  var onTap: (Int, Int) -> Unit = { _, _ -> }
  var onMouse: (MouseEvent) -> Unit = {}
  var onVolumeIndex: (Int) -> Unit = { _ -> }
  var onVolumeCommit: (Int) -> Unit = { _ -> }
  var onHostClick: () -> Unit = {}
  var onPreviewViewport: (LayoutBox) -> Unit = {}

  internal val density = resources.displayMetrics.density
  internal val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  internal val strokePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
  internal val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  internal val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  internal var pressedId: String? = null

  private var layout: RemoteLayout? = null
  private var scrollOffset = 0f
  private var downId: String? = null
  private var sliderDragging = false
  private var mouseGesture = false
  private var lastMousePoint: PixelPoint? = null
  private var scrollDragging = false
  private var lastTouchY = 0f

  init {
    isClickable = true
  }

  override fun onSizeChanged(
    w: Int,
    h: Int,
    oldw: Int,
    oldh: Int,
  ) {
    super.onSizeChanged(w, h, oldw, oldh)
    val next = computeRemoteLayout(w / density, h / density)
    layout = next
    scrollOffset = next.scrollFor(scrollOffset)
    notifyPreviewViewport()
    invalidate()
  }

  override fun onDraw(canvas: Canvas) {
    val current = layout ?: computeRemoteLayout(width / density, height / density).also { layout = it }
    scrollOffset = current.scrollFor(scrollOffset)
    canvas.save()
    canvas.scale(density, density)
    val hole = if (state.liveVideo && state.previewOn) previewViewport(current, scrollOffset) else null
    drawScreenBackground(canvas, current, hole)
    canvas.translate(0f, -scrollOffset)
    drawHeader(canvas, current, state)
    drawPreview(canvas, current, state, previewBitmap)
    drawPadCard(canvas, current, state)
    drawHostRow(canvas, current, state)
    drawHint(canvas, current)
    canvas.restore()
  }

  private fun notifyPreviewViewport() {
    val current = layout ?: return
    onPreviewViewport(previewViewport(current, scrollOffset))
  }

  override fun onTouchEvent(event: MotionEvent): Boolean {
    val current = layout ?: return false
    val x = event.x / density
    val y = event.y / density + scrollOffset
    return when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> handleDown(current, x, y, event)
      MotionEvent.ACTION_MOVE -> handleMove(current, x, y, event)
      MotionEvent.ACTION_UP -> handleUp(current, x, y, cancelled = false)
      MotionEvent.ACTION_CANCEL -> handleUp(current, x, y, cancelled = true)
      else -> true
    }
  }

  private fun handleDown(
    current: RemoteLayout,
    x: Float,
    y: Float,
    event: MotionEvent,
  ): Boolean {
    lastTouchY = event.y
    if (current.preview.contains(x, y)) {
      if (!state.previewOn) return true
      handlePreviewDown(current, x, y)
      return true
    }
    if (current.slider.contains(x, y)) {
      sliderDragging = true
      onVolumeIndex(volumeAt(current, x))
      return true
    }
    if (current.hostField.contains(x, y)) {
      pressedId = "host"
      downId = "host"
      invalidate()
      return true
    }
    val id = current.hitButton(x, y)
    if (id != null) {
      pressedId = id
      downId = id
      invalidate()
      return true
    }
    if (current.maxScroll > 0f) {
      scrollDragging = true
    }
    return true
  }

  private fun handlePreviewDown(
    current: RemoteLayout,
    x: Float,
    y: Float,
  ) {
    val hit = previewHit(current, x, y) ?: return
    if (!previewPointerIsPrimary(0)) return
    if (!state.mouseOn) {
      onTap(hit.x, hit.y)
      return
    }
    mouseGesture = true
    lastMousePoint = hit
    onMouse(MouseEvent(MouseAction.DOWN, hit.x, hit.y))
  }

  private fun handleMove(
    current: RemoteLayout,
    x: Float,
    y: Float,
    event: MotionEvent,
  ): Boolean {
    if (mouseGesture) {
      val hit = previewHit(current, x, y)
      if (hit != null) {
        lastMousePoint = hit
        onMouse(MouseEvent(MouseAction.MOVE, hit.x, hit.y))
      }
      return true
    }
    if (sliderDragging) {
      onVolumeIndex(volumeAt(current, x))
      return true
    }
    if (scrollDragging) {
      scrollOffset = current.scrollFor(scrollOffset - (event.y - lastTouchY) / density)
      lastTouchY = event.y
      notifyPreviewViewport()
      invalidate()
      return true
    }
    val active = downId ?: return true
    val over = sameTarget(current, active, x, y)
    val nextPressed = if (over) active else null
    if (pressedId != nextPressed) {
      pressedId = nextPressed
      invalidate()
    }
    return true
  }

  private fun handleUp(
    current: RemoteLayout,
    x: Float,
    y: Float,
    cancelled: Boolean,
  ): Boolean {
    if (mouseGesture) {
      finishMouseGesture(current, x, y, cancelled)
      return true
    }
    if (sliderDragging) {
      sliderDragging = false
      if (!cancelled) onVolumeCommit(volumeAt(current, x))
      return true
    }
    if (scrollDragging) {
      scrollDragging = false
      return true
    }
    val id = downId
    downId = null
    pressedId = null
    invalidate()
    if (id == null || cancelled) return true
    if (!sameTarget(current, id, x, y)) return true
    if (id == "host") onHostClick() else onButton(id)
    return true
  }

  private fun finishMouseGesture(
    current: RemoteLayout,
    x: Float,
    y: Float,
    cancelled: Boolean,
  ) {
    mouseGesture = false
    val hit = if (cancelled) null else previewHit(current, x, y)
    val point = hit ?: lastMousePoint
    lastMousePoint = null
    if (point != null) onMouse(MouseEvent(MouseAction.UP, point.x, point.y))
  }

  private fun exitMouseGesture() {
    if (!mouseGesture) return
    mouseGesture = false
    val point = lastMousePoint
    lastMousePoint = null
    if (point != null) onMouse(MouseEvent(MouseAction.UP, point.x, point.y))
  }

  private fun previewHit(
    current: RemoteLayout,
    x: Float,
    y: Float,
  ): PixelPoint? {
    val box = current.preview
    return mapTap(x - box.left, y - box.top, PreviewBox(box.width, box.height), state.screen)
  }

  private fun volumeAt(
    current: RemoteLayout,
    x: Float,
  ): Int {
    val slider = current.slider
    val clamped = x.coerceIn(slider.left, slider.right)
    return volumeIndexAtX(clamped, slider.left, slider.right)
  }

  private fun sameTarget(
    current: RemoteLayout,
    id: String,
    x: Float,
    y: Float,
  ): Boolean = if (id == "host") current.hostField.contains(x, y) else current.hitButton(x, y) == id
}
