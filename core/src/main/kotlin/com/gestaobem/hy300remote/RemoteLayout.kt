package com.gestaobem.hy300remote

data class LayoutBox(
  val left: Float,
  val top: Float,
  val right: Float,
  val bottom: Float,
) {
  val width: Float
    get() = right - left

  val height: Float
    get() = bottom - top

  fun contains(
    x: Float,
    y: Float,
  ): Boolean = x >= left && x <= right && y >= top && y <= bottom
}

data class RemoteLayout(
  val width: Float,
  val height: Float,
  val contentHeight: Float,
  val header: LayoutBox,
  val preview: LayoutBox,
  val padGroup: LayoutBox,
  val mediaGroup: LayoutBox,
  val volumeGroup: LayoutBox,
  val brightnessGroup: LayoutBox,
  val screenGroup: LayoutBox,
  val previewGroup: LayoutBox,
  val soundGroup: LayoutBox,
  val pointerGroup: LayoutBox,
  val slider: LayoutBox,
  val hostField: LayoutBox,
  val hint: LayoutBox,
  val buttons: Map<String, LayoutBox>,
) {
  val maxScroll: Float
    get() = (contentHeight - height).coerceAtLeast(0f)

  fun button(id: String): LayoutBox? = buttons[id]

  fun hitButton(
    x: Float,
    y: Float,
  ): String? = buttons.entries.firstOrNull { (_, box) -> box.contains(x, y) }?.key

  fun scrollFor(offset: Float): Float = offset.coerceIn(0f, maxScroll)
}

fun previewViewport(
  layout: RemoteLayout,
  scrollOffset: Float,
): LayoutBox {
  val box = layout.preview
  val scroll = layout.scrollFor(scrollOffset)
  return LayoutBox(box.left, box.top - scroll, box.right, box.bottom - scroll)
}

private const val SIDE_PAD = 16f
private const val MAX_CONTENT_WIDTH = 620f
private const val PAD_PAD = 10f
private const val DPAD_SIZE = 148f
private const val DPAD_GAP = 5f
private const val PANEL_GAP = 6f
private const val MEDIA_GAP = 4f
private val MEDIA_BUTTON_IDS = listOf("prev", "rew", "play_pause", "ff", "next", "stop", "speed")
private const val ROW_HEIGHT = 40f
private const val LABEL_WIDTH = 54f
private const val LABEL_GAP = 10f
private const val VOLUME_HEIGHT = 68f

fun computeRemoteLayout(
  width: Float,
  height: Float,
): RemoteLayout {
  val safeWidth = width.coerceAtLeast(1f)
  val contentW = minOf((safeWidth - SIDE_PAD * 2f).coerceAtLeast(1f), MAX_CONTENT_WIDTH)
  val left = (safeWidth - contentW) / 2f
  val right = left + contentW
  val header = LayoutBox(left, 10f, right, 34f)
  val previewTop = header.bottom + 10f
  val preview = LayoutBox(left, previewTop, right, previewTop + contentW * 9f / 16f)
  val padTop = preview.bottom + 10f
  val innerLeft = left + PAD_PAD
  val innerRight = right - PAD_PAD
  val colLeft = innerLeft + LABEL_WIDTH + LABEL_GAP
  val colRight = innerRight
  val colW = colRight - colLeft
  val buttons = LinkedHashMap<String, LayoutBox>()
  val mediaTop = padTop + PAD_PAD
  val mediaGroup = LayoutBox(innerLeft, mediaTop, innerRight, mediaTop + ROW_HEIGHT)
  layoutMedia(buttons, innerLeft, innerRight, mediaTop)
  val dpadTop = mediaGroup.bottom + PANEL_GAP
  layoutDpad(buttons, innerLeft, dpadTop, innerRight)
  val padRowBottom = dpadTop + DPAD_SIZE
  val volumeGroup = layoutVolume(buttons, innerLeft, innerRight, colLeft, colRight, colW, padRowBottom + PANEL_GAP)
  val brightnessGroup =
    layoutPair(
      buttons,
      "bright_down",
      "bright_up",
      innerLeft,
      innerRight,
      colLeft,
      colRight,
      colW,
      volumeGroup.bottom + PANEL_GAP,
    )
  val screenGroup =
    layoutPair(
      buttons,
      "lamp_off",
      "lamp_on",
      innerLeft,
      innerRight,
      colLeft,
      colRight,
      colW,
      brightnessGroup.bottom + PANEL_GAP,
    )
  val previewRowTop = screenGroup.bottom + PANEL_GAP
  val previewGroup = LayoutBox(innerLeft, previewRowTop, innerRight, previewRowTop + ROW_HEIGHT)
  buttons["preview_toggle"] = LayoutBox(colLeft, previewRowTop, colRight, previewRowTop + ROW_HEIGHT)
  val soundTop = previewGroup.bottom + PANEL_GAP
  val soundGroup = LayoutBox(innerLeft, soundTop, innerRight, soundTop + ROW_HEIGHT)
  buttons["sound_toggle"] = LayoutBox(colLeft, soundTop, colRight, soundTop + ROW_HEIGHT)
  val pointerTop = soundGroup.bottom + PANEL_GAP
  val pointerGroup = LayoutBox(innerLeft, pointerTop, innerRight, pointerTop + ROW_HEIGHT)
  buttons["mouse_toggle"] = LayoutBox(colLeft, pointerTop, colRight, pointerTop + ROW_HEIGHT)
  val padGroup = LayoutBox(left, padTop, right, pointerGroup.bottom + PAD_PAD)
  val hostTop = padGroup.bottom + 10f
  val fieldTop = hostTop + 14f + 4f
  val saveW = 76f
  val fieldH = 42f
  val hostField = LayoutBox(left, fieldTop, right - saveW - 8f, fieldTop + fieldH)
  buttons["save"] = LayoutBox(right - saveW, fieldTop, right, fieldTop + fieldH)
  val hintTop = fieldTop + fieldH + 8f
  val hint = LayoutBox(left, hintTop, right, hintTop + 14f)
  val slider = laidOutSlider(colLeft, colRight, buttons)
  return RemoteLayout(
    width = safeWidth,
    height = height,
    contentHeight = hint.bottom + 10f,
    header = header,
    preview = preview,
    padGroup = padGroup,
    mediaGroup = mediaGroup,
    volumeGroup = volumeGroup,
    brightnessGroup = brightnessGroup,
    screenGroup = screenGroup,
    previewGroup = previewGroup,
    soundGroup = soundGroup,
    pointerGroup = pointerGroup,
    slider = slider,
    hostField = hostField,
    hint = hint,
    buttons = buttons,
  )
}

private fun layoutMedia(
  buttons: MutableMap<String, LayoutBox>,
  innerLeft: Float,
  innerRight: Float,
  top: Float,
) {
  val count = MEDIA_BUTTON_IDS.size
  val keyW = (innerRight - innerLeft - MEDIA_GAP * (count - 1)) / count
  MEDIA_BUTTON_IDS.forEachIndexed { index, id ->
    val left = innerLeft + index * (keyW + MEDIA_GAP)
    buttons[id] = LayoutBox(left, top, left + keyW, top + ROW_HEIGHT)
  }
}

private fun layoutDpad(
  buttons: MutableMap<String, LayoutBox>,
  innerLeft: Float,
  top: Float,
  innerRight: Float,
) {
  val key = (DPAD_SIZE - DPAD_GAP * 2f) / 3f
  val centerCol = innerLeft + key + DPAD_GAP
  val secondRow = top + key + DPAD_GAP
  val thirdRow = top + 2f * (key + DPAD_GAP)
  buttons["up"] = LayoutBox(centerCol, top, centerCol + key, top + key)
  buttons["left"] = LayoutBox(innerLeft, secondRow, innerLeft + key, secondRow + key)
  buttons["ok"] = LayoutBox(centerCol, secondRow, centerCol + key, secondRow + key)
  val rightCol = innerLeft + 2f * (key + DPAD_GAP)
  buttons["right"] = LayoutBox(rightCol, secondRow, rightCol + key, secondRow + key)
  buttons["down"] = LayoutBox(centerCol, thirdRow, centerCol + key, thirdRow + key)
  val transportLeft = innerLeft + DPAD_SIZE + 10f
  val transportGap = 6f
  val transportH = (DPAD_SIZE - transportGap * 2f) / 3f
  buttons["back"] = LayoutBox(transportLeft, top, innerRight, top + transportH)
  buttons["home"] =
    LayoutBox(transportLeft, top + transportH + transportGap, innerRight, top + 2f * transportH + transportGap)
  buttons["power"] = LayoutBox(transportLeft, top + 2f * (transportH + transportGap), innerRight, top + DPAD_SIZE)
}

private fun layoutVolume(
  buttons: MutableMap<String, LayoutBox>,
  innerLeft: Float,
  innerRight: Float,
  colLeft: Float,
  colRight: Float,
  colW: Float,
  top: Float,
): LayoutBox {
  val group = LayoutBox(innerLeft, top, innerRight, top + VOLUME_HEIGHT)
  val keyGap = 6f
  val keyH = 36f
  val keyW = (colW - keyGap * 2f) / 3f
  buttons["vol_down"] = LayoutBox(colLeft, top, colLeft + keyW, top + keyH)
  buttons["mute"] = LayoutBox(colLeft + keyW + keyGap, top, colLeft + 2f * keyW + keyGap, top + keyH)
  buttons["vol_up"] = LayoutBox(colLeft + 2f * (keyW + keyGap), top, colRight, top + keyH)
  return group
}

private fun layoutPair(
  buttons: MutableMap<String, LayoutBox>,
  firstId: String,
  secondId: String,
  innerLeft: Float,
  innerRight: Float,
  colLeft: Float,
  colRight: Float,
  colW: Float,
  top: Float,
): LayoutBox {
  val group = LayoutBox(innerLeft, top, innerRight, top + ROW_HEIGHT)
  val gap = 6f
  val keyW = (colW - gap) / 2f
  buttons[firstId] = LayoutBox(colLeft, top, colLeft + keyW, top + ROW_HEIGHT)
  buttons[secondId] = LayoutBox(colLeft + keyW + gap, top, colRight, top + ROW_HEIGHT)
  return group
}

private fun laidOutSlider(
  colLeft: Float,
  colRight: Float,
  buttons: Map<String, LayoutBox>,
): LayoutBox {
  val volDown = buttons.getValue("vol_down")
  val top = volDown.bottom + 4f
  return LayoutBox(colLeft + 30f, top, colRight - 30f, top + 28f)
}
