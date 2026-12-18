package com.gestaobem.hy300remoto.kotlin

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.gestaobem.hy300remote.LayoutBox
import com.gestaobem.hy300remote.RemoteLayout
import com.gestaobem.hy300remote.RemoteState
import com.gestaobem.hy300remote.StatusKind

internal fun RemoteView.drawScreenBackground(
  canvas: Canvas,
  layout: RemoteLayout,
  hole: LayoutBox?,
) {
  fillPaint.color = BG
  if (hole == null) {
    canvas.drawRect(0f, 0f, layout.width, layout.height, fillPaint)
    return
  }
  val path =
    Path().apply {
      fillType = Path.FillType.EVEN_ODD
      addRect(RectF(0f, 0f, layout.width, layout.height), Path.Direction.CW)
      addRoundRect(
        RectF(hole.left, hole.top, hole.right, hole.bottom),
        PREVIEW_RADIUS,
        PREVIEW_RADIUS,
        Path.Direction.CW,
      )
    }
  canvas.drawPath(path, fillPaint)
}

internal fun RemoteView.drawHeader(
  canvas: Canvas,
  layout: RemoteLayout,
  state: RemoteState,
) {
  val header = layout.header
  val cy = (header.top + header.bottom) / 2f
  val markSize = 14f
  val markLeft = header.left
  drawBox(canvas, LayoutBox(markLeft, cy - markSize / 2f, markLeft + markSize, cy + markSize / 2f), 4f, ACCENT)
  drawBox(
    canvas,
    LayoutBox(markLeft + 4f, cy - 3f, markLeft + 10f, cy + 3f),
    2f,
    ACCENT_INK,
  )
  val brandX = markLeft + markSize + 10f
  prepareText(13f, INK, bold = true, letterSpacing = 0.14f)
  canvas.drawText("HY300", brandX, cy + 4.5f, textPaint)
  val brandW = textPaint.measureText("HY300")
  textPaint.letterSpacing = 0f
  drawLabel(canvas, "Remoto", brandX + brandW + 8f, cy + 4.2f, 12f, INK_DIM)
  drawStatus(canvas, header, state, cy)
}

private fun RemoteView.drawStatus(
  canvas: Canvas,
  header: LayoutBox,
  state: RemoteState,
  cy: Float,
) {
  val color =
    when (state.status) {
      StatusKind.CONNECTED -> GOOD
      StatusKind.OFF, StatusKind.ERROR -> WARN
      else -> INK_DIM
    }
  prepareText(12f, color, align = Paint.Align.RIGHT)
  val shown = fitLabel(state.statusText(), header.width * 0.62f)
  val width = textPaint.measureText(shown)
  canvas.drawText(shown, header.right, cy + 4.2f, textPaint)
  textPaint.textAlign = Paint.Align.LEFT
  fillPaint.color = color
  canvas.drawCircle(header.right - width - 12f, cy, 4f, fillPaint)
}

internal fun RemoteView.drawPreview(
  canvas: Canvas,
  layout: RemoteLayout,
  state: RemoteState,
  bitmap: Bitmap?,
) {
  val box = layout.preview
  if (!state.liveVideo || !state.previewOn) {
    drawBox(canvas, box, PREVIEW_RADIUS, SCREEN_BG)
    if (state.previewOn && bitmap != null && bitmap.width > 0 && bitmap.height > 0) {
      drawPreviewBitmap(canvas, box, bitmap)
    } else {
      drawPreviewPlaceholder(canvas, box, state)
    }
  }
  val border = if (state.mouseOn) GOOD else LINE_STRONG
  drawBox(canvas, box, PREVIEW_RADIUS, null, border, if (state.mouseOn) 2f else 1f)
}

private fun RemoteView.drawPreviewPlaceholder(
  canvas: Canvas,
  box: LayoutBox,
  state: RemoteState,
) {
  val label =
    when {
      !state.previewOn -> "preview desligado"
      state.status == StatusKind.CONNECTING -> "conectando…"
      state.status == StatusKind.OFF -> "desligado"
      else -> "sem sinal"
    }
  drawLabel(
    canvas,
    label,
    (box.left + box.right) / 2f,
    (box.top + box.bottom) / 2f + 4.5f,
    13f,
    INK_DIM,
    align = Paint.Align.CENTER,
  )
}

private fun RemoteView.drawPreviewBitmap(
  canvas: Canvas,
  box: LayoutBox,
  bitmap: Bitmap,
) {
  canvas.save()
  val clip =
    Path().apply {
      addRoundRect(RectF(box.left, box.top, box.right, box.bottom), PREVIEW_RADIUS, PREVIEW_RADIUS, Path.Direction.CW)
    }
  canvas.clipPath(clip)
  val scale = minOf(box.width / bitmap.width, box.height / bitmap.height)
  val drawW = bitmap.width * scale
  val drawH = bitmap.height * scale
  val left = box.left + (box.width - drawW) / 2f
  val top = box.top + (box.height - drawH) / 2f
  canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), bitmapPaint)
  canvas.restore()
}

internal fun RemoteView.drawHostRow(
  canvas: Canvas,
  layout: RemoteLayout,
  state: RemoteState,
) {
  fillPaint.color = LINE
  canvas.drawRect(
    layout.header.left,
    layout.padGroup.bottom + 4f,
    layout.header.right,
    layout.padGroup.bottom + 5f,
    fillPaint,
  )
  val field = layout.hostField
  drawLabel(canvas, "Host do projetor", layout.header.left, field.top - 6f, 11.5f, INK_DIM, bold = true)
  val focused = pressedId == "host"
  drawBox(canvas, field, 8f, SURFACE, if (focused) ACCENT else LINE_STRONG, if (focused) 2f else 1f)
  val cy = (field.top + field.bottom) / 2f
  drawLabel(canvas, state.host, field.left + 12f, cy + 4.6f, 13f, INK, mono = true, maxWidth = field.width - 24f)
  val save = layout.button("save")!!
  drawKey(canvas, save, "save", radius = 10f)
  val saveCy = (save.top + save.bottom) / 2f
  drawLabel(
    canvas,
    "Salvar",
    (save.left + save.right) / 2f,
    saveCy + 4.2f,
    13f,
    INK,
    bold = true,
    align = Paint.Align.CENTER,
  )
}

internal fun RemoteView.drawHint(
  canvas: Canvas,
  layout: RemoteLayout,
) {
  drawLabel(
    canvas,
    "toque no visor · pad · volume · brilho · tela · mouse",
    (layout.hint.left + layout.hint.right) / 2f,
    layout.hint.top + 11f,
    10.5f,
    INK_DIM,
    align = Paint.Align.CENTER,
    maxWidth = layout.hint.width,
  )
}
