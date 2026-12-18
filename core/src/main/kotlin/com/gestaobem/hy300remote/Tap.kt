package com.gestaobem.hy300remote

import kotlin.math.roundToInt

data class ScreenSize(
  val width: Int,
  val height: Int,
)

data class PreviewBox(
  val width: Float,
  val height: Float,
)

data class PixelPoint(
  val x: Int,
  val y: Int,
)

val HY300_SCREEN = ScreenSize(1280, 720)

fun mapTap(
  clickX: Float,
  clickY: Float,
  preview: PreviewBox,
  screen: ScreenSize = HY300_SCREEN,
): PixelPoint? {
  if (preview.width <= 0f || preview.height <= 0f || screen.width <= 0 || screen.height <= 0) return null
  val scale = minOf(preview.width / screen.width, preview.height / screen.height)
  if (scale <= 0f) return null
  val contentW = screen.width * scale
  val contentH = screen.height * scale
  val offX = (preview.width - contentW) / 2f
  val offY = (preview.height - contentH) / 2f
  if (clickX < offX || clickY < offY || clickX > offX + contentW || clickY > offY + contentH) return null
  val x = ((clickX - offX) / scale).roundToInt().coerceIn(0, screen.width - 1)
  val y = ((clickY - offY) / scale).roundToInt().coerceIn(0, screen.height - 1)
  return PixelPoint(x, y)
}

fun previewPointerIsPrimary(button: Int): Boolean = button == 0
