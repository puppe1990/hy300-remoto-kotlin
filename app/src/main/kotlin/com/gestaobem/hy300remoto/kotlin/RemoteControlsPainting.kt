package com.gestaobem.hy300remoto.kotlin

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.gestaobem.hy300remote.LayoutBox
import com.gestaobem.hy300remote.RemoteLayout
import com.gestaobem.hy300remote.RemoteState
import com.gestaobem.hy300remote.VOLUME_MAX

internal fun RemoteView.drawPadCard(
  canvas: Canvas,
  layout: RemoteLayout,
  state: RemoteState,
) {
  drawBox(canvas, layout.padGroup, 16f, SURFACE, LINE)
  drawMedia(canvas, layout)
  drawDpad(canvas, layout)
  drawTransport(canvas, layout)
  drawVolume(canvas, layout, state)
  drawBrightness(canvas, layout, state)
  drawScreen(canvas, layout)
  drawPreviewToggle(canvas, layout, state)
  drawSoundToggle(canvas, layout, state)
  drawPointer(canvas, layout, state)
}

private fun RemoteView.drawMedia(
  canvas: Canvas,
  layout: RemoteLayout,
) {
  iconKey(canvas, layout.button("prev")!!, "prev", RemoteIcon.PREVIOUS, 18f)
  iconKey(canvas, layout.button("rew")!!, "rew", RemoteIcon.REWIND, 18f)
  iconKey(canvas, layout.button("play_pause")!!, "play_pause", RemoteIcon.PLAY_PAUSE, 18f)
  iconKey(canvas, layout.button("ff")!!, "ff", RemoteIcon.FAST_FORWARD, 18f)
  iconKey(canvas, layout.button("next")!!, "next", RemoteIcon.NEXT, 18f)
  iconKey(canvas, layout.button("stop")!!, "stop", RemoteIcon.STOP, 18f)
  drawIconLabelButton(canvas, layout.button("speed")!!, "speed", "Vel", RemoteIcon.SPEED, fontSize = 10f)
}

private fun RemoteView.drawDpad(
  canvas: Canvas,
  layout: RemoteLayout,
) {
  iconKey(canvas, layout.button("up")!!, "up", RemoteIcon.UP)
  iconKey(canvas, layout.button("left")!!, "left", RemoteIcon.LEFT)
  iconKey(canvas, layout.button("right")!!, "right", RemoteIcon.RIGHT)
  iconKey(canvas, layout.button("down")!!, "down", RemoteIcon.DOWN)
  val ok = layout.button("ok")!!
  val okFill = if (pressedId == "ok") ACCENT_HOVER else ACCENT
  drawBox(canvas, ok, 14f, okFill, ACCENT)
  val cx = (ok.left + ok.right) / 2f
  val cy = (ok.top + ok.bottom) / 2f
  drawLabel(canvas, "OK", cx, cy + 4.6f, 13f, ACCENT_INK, bold = true, align = Paint.Align.CENTER)
}

private fun RemoteView.iconKey(
  canvas: Canvas,
  box: LayoutBox,
  id: String,
  icon: RemoteIcon,
  iconSize: Float = 20f,
) {
  drawKey(canvas, box, id, radius = 12f)
  drawRemoteIcon(canvas, icon, (box.left + box.right) / 2f, (box.top + box.bottom) / 2f, iconSize, INK)
}

private fun RemoteView.drawTransport(
  canvas: Canvas,
  layout: RemoteLayout,
) {
  drawIconLabelButton(canvas, layout.button("back")!!, "back", "Voltar", RemoteIcon.BACK, fontSize = 12.5f)
  drawIconLabelButton(canvas, layout.button("home")!!, "home", "Home", RemoteIcon.HOME, fontSize = 12.5f)
  drawIconLabelButton(
    canvas,
    layout.button("power")!!,
    "power",
    "Power",
    RemoteIcon.POWER,
    fontSize = 12.5f,
    iconColor = ACCENT,
  )
}

private fun RemoteView.drawVolume(
  canvas: Canvas,
  layout: RemoteLayout,
  state: RemoteState,
) {
  val group = layout.volumeGroup
  drawLabel(canvas, "Volume", group.left, group.top + 14f, 11f, INK_DIM, bold = true, letterSpacing = 0.03f)
  val valueRight = layout.button("vol_down")!!.left - 10f
  val baseline = group.top + 48f
  prepareText(10.5f, INK_DIM, bold = true, align = Paint.Align.RIGHT)
  val unit = "/ $VOLUME_MAX"
  val unitW = textPaint.measureText(unit)
  canvas.drawText(unit, valueRight, baseline, textPaint)
  drawLabel(
    canvas,
    state.volume.toString(),
    valueRight - unitW - 3f,
    baseline,
    19f,
    INK,
    bold = true,
    align = Paint.Align.RIGHT,
  )
  drawIconLabelButton(canvas, layout.button("vol_down")!!, "vol_down", "Vol −", RemoteIcon.VOL_DOWN)
  drawIconLabelButton(canvas, layout.button("mute")!!, "mute", "Mudo", RemoteIcon.MUTE)
  drawIconLabelButton(canvas, layout.button("vol_up")!!, "vol_up", "Vol +", RemoteIcon.VOL_UP)
  drawVolumeSlider(canvas, layout, state)
}

private fun RemoteView.drawVolumeSlider(
  canvas: Canvas,
  layout: RemoteLayout,
  state: RemoteState,
) {
  val slider = layout.slider
  val cy = (slider.top + slider.bottom) / 2f
  drawLabel(canvas, "0", slider.left - 15f, cy + 3.5f, 10f, INK_DIM, align = Paint.Align.CENTER)
  drawLabel(canvas, "$VOLUME_MAX", slider.right + 15f, cy + 3.5f, 10f, INK_DIM, align = Paint.Align.CENTER)
  val trackH = 5f
  drawBox(canvas, LayoutBox(slider.left, cy - trackH / 2f, slider.right, cy + trackH / 2f), 2.5f, LINE_STRONG)
  val fraction = state.volume.coerceIn(0, VOLUME_MAX) / VOLUME_MAX.toFloat()
  val thumbX = slider.left + fraction * slider.width
  if (thumbX > slider.left) {
    drawBox(canvas, LayoutBox(slider.left, cy - trackH / 2f, thumbX, cy + trackH / 2f), 2.5f, ACCENT)
  }
  fillPaint.color = INK
  canvas.drawCircle(thumbX, cy, 10f, fillPaint)
  strokePaint.color = ACCENT
  strokePaint.strokeWidth = 3f
  canvas.drawCircle(thumbX, cy, 10f, strokePaint)
}

private fun RemoteView.drawBrightness(
  canvas: Canvas,
  layout: RemoteLayout,
  state: RemoteState,
) {
  val group = layout.brightnessGroup
  drawLabel(canvas, "Brilho", group.left, group.top + 15f, 11f, INK_DIM, bold = true, letterSpacing = 0.03f)
  drawLabel(canvas, "${state.brightness}%", group.left, group.top + 32f, 13f, INK, bold = true)
  drawIconLabelButton(canvas, layout.button("bright_down")!!, "bright_down", "Brilho −", RemoteIcon.SUN)
  drawIconLabelButton(canvas, layout.button("bright_up")!!, "bright_up", "Brilho +", RemoteIcon.SUN)
}

private fun RemoteView.drawScreen(
  canvas: Canvas,
  layout: RemoteLayout,
) {
  val group = layout.screenGroup
  drawLabel(
    canvas,
    "Tela",
    group.left,
    (group.top + group.bottom) / 2f + 4f,
    11f,
    INK_DIM,
    bold = true,
    letterSpacing = 0.03f,
  )
  drawIconLabelButton(canvas, layout.button("lamp_off")!!, "lamp_off", "Tela off", RemoteIcon.SCREEN)
  drawIconLabelButton(canvas, layout.button("lamp_on")!!, "lamp_on", "Tela on", RemoteIcon.SCREEN)
}

private fun RemoteView.drawToggleRow(
  canvas: Canvas,
  group: LayoutBox,
  box: LayoutBox,
  id: String,
  label: String,
  title: String,
  icon: RemoteIcon,
  on: Boolean,
) {
  val cy = (group.top + group.bottom) / 2f
  drawLabel(canvas, label, group.left, cy + 4f, 11f, INK_DIM, bold = true, letterSpacing = 0.03f)
  val stroke = if (on) GOOD else LINE
  val ink = if (on) GOOD else INK
  drawKey(canvas, box, id, stroke = stroke)
  drawRemoteIcon(canvas, icon, box.left + 20f, cy, 16f, ink)
  drawLabel(canvas, title, box.left + 34f, cy + 4.2f, 12.5f, ink, bold = true)
  drawModeSwitch(canvas, box.right - 12f - 32f, cy, on)
}

private fun RemoteView.drawPreviewToggle(
  canvas: Canvas,
  layout: RemoteLayout,
  state: RemoteState,
) {
  drawToggleRow(
    canvas,
    layout.previewGroup,
    layout.button("preview_toggle")!!,
    "preview_toggle",
    "Preview",
    "Preview da tela",
    RemoteIcon.EYE,
    state.previewOn,
  )
}

private fun RemoteView.drawSoundToggle(
  canvas: Canvas,
  layout: RemoteLayout,
  state: RemoteState,
) {
  drawToggleRow(
    canvas,
    layout.soundGroup,
    layout.button("sound_toggle")!!,
    "sound_toggle",
    "Som",
    "Som do projetor",
    RemoteIcon.SOUND,
    state.soundOn,
  )
}

private fun RemoteView.drawPointer(
  canvas: Canvas,
  layout: RemoteLayout,
  state: RemoteState,
) {
  drawToggleRow(
    canvas,
    layout.pointerGroup,
    layout.button("mouse_toggle")!!,
    "mouse_toggle",
    "Toque",
    "Modo mouse",
    RemoteIcon.MOUSE,
    state.mouseOn,
  )
}

private fun RemoteView.drawModeSwitch(
  canvas: Canvas,
  left: Float,
  cy: Float,
  on: Boolean,
) {
  val width = 32f
  val height = 18f
  val top = cy - height / 2f
  drawBox(canvas, LayoutBox(left, top, left + width, top + height), 9f, SURFACE_KEY, if (on) GOOD else LINE_STRONG)
  val knob = 12f
  val knobLeft = if (on) left + width - 2f - knob else left + 2f
  fillPaint.color = if (on) GOOD else INK_DIM
  canvas.drawRoundRect(RectF(knobLeft, top + 3f, knobLeft + knob, top + 3f + knob), 3f, 3f, fillPaint)
}
