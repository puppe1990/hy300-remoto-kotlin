package com.gestaobem.hy300remoto.kotlin

import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF

internal enum class RemoteIcon {
  UP,
  DOWN,
  LEFT,
  RIGHT,
  BACK,
  HOME,
  POWER,
  VOL_DOWN,
  VOL_UP,
  MUTE,
  SOUND,
  SUN,
  SCREEN,
  MOUSE,
  EYE,
  PREVIOUS,
  REWIND,
  PLAY_PAUSE,
  FAST_FORWARD,
  NEXT,
  STOP,
  SPEED,
}

private class IconMapper(
  private val cx: Float,
  private val cy: Float,
  size: Float,
) {
  val scale: Float = size / 24f
  val strokeWidth: Float = (2f * scale).coerceAtLeast(1f)

  fun x(v: Float): Float = cx + (v - 12f) * scale

  fun y(v: Float): Float = cy + (v - 12f) * scale

  fun path(
    vararg points: Pair<Float, Float>,
    close: Boolean = false,
  ): Path {
    val p = Path()
    points.forEachIndexed { index, (px, py) ->
      if (index == 0) p.moveTo(x(px), y(py)) else p.lineTo(x(px), y(py))
    }
    if (close) p.close()
    return p
  }
}

internal fun RemoteView.drawRemoteIcon(
  canvas: Canvas,
  icon: RemoteIcon,
  cx: Float,
  cy: Float,
  size: Float,
  color: Int,
) {
  val m = IconMapper(cx, cy, size)
  when (icon) {
    RemoteIcon.UP -> line(canvas, m, color, 6f to 14.5f, 12f to 8.5f, 18f to 14.5f)
    RemoteIcon.DOWN -> line(canvas, m, color, 6f to 9.5f, 12f to 15.5f, 18f to 9.5f)
    RemoteIcon.LEFT -> line(canvas, m, color, 14.5f to 6f, 8.5f to 12f, 14.5f to 18f)
    RemoteIcon.RIGHT -> line(canvas, m, color, 9.5f to 6f, 15.5f to 12f, 9.5f to 18f)
    RemoteIcon.BACK -> drawBack(canvas, m, color)
    RemoteIcon.HOME -> drawHome(canvas, m, color)
    RemoteIcon.POWER -> drawPower(canvas, m, color)
    RemoteIcon.VOL_DOWN, RemoteIcon.VOL_UP, RemoteIcon.MUTE, RemoteIcon.SOUND ->
      drawSpeaker(canvas, m, color, icon)
    RemoteIcon.SUN -> drawSun(canvas, m, color)
    RemoteIcon.SCREEN -> drawScreen(canvas, m, color)
    RemoteIcon.MOUSE -> drawMouse(canvas, m, color)
    RemoteIcon.EYE -> drawEye(canvas, m, color)
    RemoteIcon.PREVIOUS -> drawPrevious(canvas, m, color)
    RemoteIcon.REWIND -> drawRewind(canvas, m, color)
    RemoteIcon.PLAY_PAUSE -> drawPlayPause(canvas, m, color)
    RemoteIcon.FAST_FORWARD -> drawFastForward(canvas, m, color)
    RemoteIcon.NEXT -> drawNext(canvas, m, color)
    RemoteIcon.STOP -> drawStop(canvas, m, color)
    RemoteIcon.SPEED -> drawSpeed(canvas, m, color)
  }
}

private fun RemoteView.line(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
  vararg points: Pair<Float, Float>,
) {
  drawSingleLineIcon(canvas, m.path(*points), color, m.strokeWidth)
}

private fun RemoteView.drawBack(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  line(canvas, m, color, 19f to 12f, 5f to 12f)
  line(canvas, m, color, 11f to 6f, 5f to 12f, 11f to 18f)
}

private fun RemoteView.drawHome(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  val p =
    m.path(
      4f to 10.5f,
      12f to 4f,
      20f to 10.5f,
      20f to 21f,
      14f to 21f,
      14f to 15f,
      10f to 15f,
      10f to 21f,
      4f to 21f,
      close = true,
    )
  drawSingleLineIcon(canvas, p, color, m.strokeWidth)
}

private fun RemoteView.drawPower(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  line(canvas, m, color, 12f to 3f, 12f to 12f)
  strokePaint.color = color
  strokePaint.strokeWidth = m.strokeWidth
  val oval = RectF(m.x(4.5f), m.y(4.5f), m.x(19.5f), m.y(19.5f))
  canvas.drawArc(oval, -60f, 300f, false, strokePaint)
}

private fun RemoteView.drawSpeaker(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
  icon: RemoteIcon,
) {
  val speaker =
    m.path(4f to 9.5f, 7f to 9.5f, 11.5f to 6f, 11.5f to 18f, 7f to 14.5f, 4f to 14.5f, close = true)
  drawSingleLineIcon(canvas, speaker, color, m.strokeWidth)
  when (icon) {
    RemoteIcon.VOL_DOWN -> line(canvas, m, color, 15f to 12f, 19f to 12f)
    RemoteIcon.VOL_UP -> drawVolumePlus(canvas, m, color)
    RemoteIcon.SOUND -> drawSpeakerWaves(canvas, m, color)
    else -> drawMuteCross(canvas, m, color)
  }
}

private fun RemoteView.drawVolumePlus(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  line(canvas, m, color, 15f to 12f, 19f to 12f)
  line(canvas, m, color, 17f to 10f, 17f to 14f)
}

private fun RemoteView.drawMuteCross(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  line(canvas, m, color, 15.5f to 9.5f, 19.5f to 14.5f)
  line(canvas, m, color, 19.5f to 9.5f, 15.5f to 14.5f)
}

private fun RemoteView.drawSpeakerWaves(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  strokePaint.color = color
  strokePaint.strokeWidth = m.strokeWidth
  val near = RectF(m.x(13.5f), m.y(8f), m.x(19.5f), m.y(16f))
  val far = RectF(m.x(13.5f), m.y(4.5f), m.x(23.5f), m.y(19.5f))
  canvas.drawArc(near, -50f, 100f, false, strokePaint)
  canvas.drawArc(far, -50f, 100f, false, strokePaint)
}

private fun RemoteView.drawSun(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  strokePaint.color = color
  strokePaint.strokeWidth = m.strokeWidth
  canvas.drawCircle(m.x(12f), m.y(12f), 3.25f * m.scale, strokePaint)
  val rays =
    arrayOf(
      (12f to 3f) to (12f to 5f),
      (12f to 19f) to (12f to 21f),
      (3f to 12f) to (5f to 12f),
      (19f to 12f) to (21f to 12f),
      (5.6f to 5.6f) to (7f to 7f),
      (17f to 17f) to (18.4f to 18.4f),
      (18.4f to 5.6f) to (17f to 7f),
      (7f to 17f) to (5.6f to 18.4f),
    )
  for ((from, to) in rays) {
    line(canvas, m, color, from, to)
  }
}

private fun RemoteView.drawScreen(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  strokePaint.color = color
  strokePaint.strokeWidth = m.strokeWidth
  val screen = RectF(m.x(3f), m.y(5f), m.x(21f), m.y(17f))
  canvas.drawRoundRect(screen, 2f * m.scale, 2f * m.scale, strokePaint)
  line(canvas, m, color, 8f to 21f, 16f to 21f)
  line(canvas, m, color, 12f to 17f, 12f to 21f)
}

private fun RemoteView.drawMouse(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  val p = m.path(5f to 3.5f, 19f to 11f, 13f to 12.8f, 10.4f to 18.6f, close = true)
  drawSingleLineIcon(canvas, p, color, m.strokeWidth)
}

private fun RemoteView.drawEye(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  val eye =
    Path().apply {
      moveTo(m.x(2.5f), m.y(12f))
      quadTo(m.x(12f), m.y(4f), m.x(21.5f), m.y(12f))
      quadTo(m.x(12f), m.y(20f), m.x(2.5f), m.y(12f))
      close()
    }
  drawSingleLineIcon(canvas, eye, color, m.strokeWidth)
  strokePaint.color = color
  strokePaint.strokeWidth = m.strokeWidth
  canvas.drawCircle(m.x(12f), m.y(12f), 3f * m.scale, strokePaint)
}

private fun RemoteView.drawPrevious(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  line(canvas, m, color, 6f to 6f, 6f to 18f)
  val triangle = m.path(18f to 6f, 10f to 12f, 18f to 18f, close = true)
  drawSingleLineIcon(canvas, triangle, color, m.strokeWidth)
}

private fun RemoteView.drawNext(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  val triangle = m.path(6f to 6f, 14f to 12f, 6f to 18f, close = true)
  drawSingleLineIcon(canvas, triangle, color, m.strokeWidth)
  line(canvas, m, color, 18f to 6f, 18f to 18f)
}

private fun RemoteView.drawRewind(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  line(canvas, m, color, 11f to 6f, 6f to 12f, 11f to 18f)
  line(canvas, m, color, 18f to 6f, 13f to 12f, 18f to 18f)
}

private fun RemoteView.drawFastForward(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  line(canvas, m, color, 6f to 6f, 11f to 12f, 6f to 18f)
  line(canvas, m, color, 13f to 6f, 18f to 12f, 13f to 18f)
}

private fun RemoteView.drawPlayPause(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  val triangle = m.path(5f to 4.5f, 13f to 12f, 5f to 19.5f, close = true)
  drawSingleLineIcon(canvas, triangle, color, m.strokeWidth)
  line(canvas, m, color, 16f to 6f, 16f to 18f)
  line(canvas, m, color, 19.5f to 6f, 19.5f to 18f)
}

private fun RemoteView.drawStop(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  val square = m.path(6f to 6f, 18f to 6f, 18f to 18f, 6f to 18f, close = true)
  drawSingleLineIcon(canvas, square, color, m.strokeWidth)
}

private fun RemoteView.drawSpeed(
  canvas: Canvas,
  m: IconMapper,
  color: Int,
) {
  strokePaint.color = color
  strokePaint.strokeWidth = m.strokeWidth
  val gauge = RectF(m.x(4f), m.y(7f), m.x(20f), m.y(23f))
  canvas.drawArc(gauge, 195f, 150f, false, strokePaint)
  line(canvas, m, color, 12f to 15f, 16f to 9.5f)
  fillPaint.color = color
  canvas.drawCircle(m.x(12f), m.y(15f), 1.5f * m.scale, fillPaint)
}
