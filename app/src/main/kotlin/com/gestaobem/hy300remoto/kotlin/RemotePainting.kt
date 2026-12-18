package com.gestaobem.hy300remoto.kotlin

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.gestaobem.hy300remote.LayoutBox

internal fun RemoteView.drawBox(
  canvas: Canvas,
  box: LayoutBox,
  radius: Float,
  fillColor: Int?,
  strokeColor: Int? = null,
  strokeWidth: Float = 1f,
) {
  val rect = RectF(box.left, box.top, box.right, box.bottom)
  if (fillColor != null) {
    fillPaint.color = fillColor
    canvas.drawRoundRect(rect, radius, radius, fillPaint)
  }
  if (strokeColor != null) {
    strokePaint.color = strokeColor
    strokePaint.strokeWidth = strokeWidth
    canvas.drawRoundRect(rect, radius, radius, strokePaint)
  }
}

internal fun RemoteView.prepareText(
  size: Float,
  color: Int,
  bold: Boolean = false,
  align: Paint.Align = Paint.Align.LEFT,
  letterSpacing: Float = 0f,
  mono: Boolean = false,
) {
  textPaint.textSize = size
  textPaint.color = color
  textPaint.typeface =
    when {
      mono -> Typeface.MONOSPACE
      bold -> Typeface.DEFAULT_BOLD
      else -> Typeface.DEFAULT
    }
  textPaint.textAlign = align
  textPaint.letterSpacing = letterSpacing
}

internal fun RemoteView.fitLabel(
  label: String,
  maxWidth: Float,
): String {
  if (textPaint.measureText(label) <= maxWidth) return label
  var cut = label.length
  while (cut > 1 && textPaint.measureText(label.substring(0, cut) + "…") > maxWidth) cut--
  return label.substring(0, cut) + "…"
}

internal fun RemoteView.drawLabel(
  canvas: Canvas,
  label: String,
  x: Float,
  y: Float,
  size: Float,
  color: Int,
  bold: Boolean = false,
  align: Paint.Align = Paint.Align.LEFT,
  letterSpacing: Float = 0f,
  mono: Boolean = false,
  maxWidth: Float = 0f,
) {
  prepareText(size, color, bold, align, letterSpacing, mono)
  val shown = if (maxWidth > 0f) fitLabel(label, maxWidth) else label
  canvas.drawText(shown, x, y, textPaint)
  textPaint.letterSpacing = 0f
  textPaint.textAlign = Paint.Align.LEFT
}

internal fun RemoteView.drawSingleLineIcon(
  canvas: Canvas,
  path: Path,
  color: Int,
  strokeWidth: Float,
) {
  strokePaint.color = color
  strokePaint.strokeWidth = strokeWidth
  canvas.drawPath(path, strokePaint)
}

internal fun RemoteView.drawKey(
  canvas: Canvas,
  box: LayoutBox,
  id: String,
  fill: Int = SURFACE_KEY,
  stroke: Int = LINE,
  radius: Float = 10f,
) {
  val color = if (pressedId == id) SURFACE_PRESS else fill
  drawBox(canvas, box, radius, color, stroke)
}

internal fun RemoteView.drawIconLabelButton(
  canvas: Canvas,
  box: LayoutBox,
  id: String,
  label: String,
  icon: RemoteIcon,
  fontSize: Float = 11.5f,
  iconColor: Int = INK,
) {
  drawKey(canvas, box, id)
  val cx = (box.left + box.right) / 2f
  val cy = (box.top + box.bottom) / 2f
  val iconSize = 15f
  val gap = 4f
  prepareText(fontSize, INK, bold = true)
  val width = textPaint.measureText(label)
  val total = iconSize + gap + width
  val start = cx - total / 2f
  drawRemoteIcon(canvas, icon, start + iconSize / 2f, cy, iconSize, iconColor)
  drawLabel(canvas, label, start + iconSize + gap, cy + fontSize * 0.36f, fontSize, INK, bold = true)
}
