package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutTest {
  private val faker = seededFaker()

  private val expectedIds =
    setOf(
      "up",
      "down",
      "left",
      "right",
      "ok",
      "back",
      "home",
      "power",
      "vol_down",
      "mute",
      "vol_up",
      "bright_down",
      "bright_up",
      "lamp_off",
      "lamp_on",
      "mouse_toggle",
      "preview_toggle",
      "sound_toggle",
      "prev",
      "rew",
      "play_pause",
      "ff",
      "next",
      "stop",
      "speed",
      "save",
    )

  @Test
  fun portraitLayoutHasAllRemoteControls() {
    val layout = computeRemoteLayout(411f, 900f)
    assertEquals(expectedIds, layout.buttons.keys)
    assertEquals(0f, layout.maxScroll)
    assertTrue(layout.contentHeight <= 900f)
    assertTrue(layout.preview.width / layout.preview.height in 1.77f..1.78f)
    assertTrue(layout.header.bottom < layout.preview.top)
    assertTrue(layout.preview.bottom < layout.padGroup.top)
    assertTrue(layout.padGroup.bottom < layout.hostField.top)
    assertTrue(layout.hostField.bottom < layout.hint.top)
  }

  @Test
  fun mediaRowSitsAtTopOfPadCardWithSevenKeys() {
    val layout = computeRemoteLayout(411f, 900f)
    val ids = listOf("prev", "rew", "play_pause", "ff", "next", "stop", "speed")
    assertTrue(layout.padGroup.top < layout.mediaGroup.top)
    assertTrue(layout.mediaGroup.bottom < layout.button("up")!!.top)
    assertTrue(layout.mediaGroup.height <= 40f)
    var previousRight = layout.mediaGroup.left
    for (id in ids) {
      val box = layout.button(id)!!
      assertTrue("$id fora da media row", box.left >= layout.mediaGroup.left && box.right <= layout.mediaGroup.right)
      assertTrue(box.top >= layout.mediaGroup.top && box.bottom <= layout.mediaGroup.bottom)
      assertTrue("$id sobreposto", box.left >= previousRight)
      previousRight = box.right
      assertEquals(id, layout.hitButton((box.left + box.right) / 2f, (box.top + box.bottom) / 2f))
    }
    assertEquals(0f, layout.maxScroll)
  }

  @Test
  fun toggleRowsSitBetweenScreenAndHostInOrder() {
    val layout = computeRemoteLayout(411f, 900f)
    assertTrue(layout.screenGroup.bottom < layout.previewGroup.top)
    assertTrue(layout.previewGroup.bottom < layout.soundGroup.top)
    assertTrue(layout.soundGroup.bottom < layout.pointerGroup.top)
    val box = layout.button("sound_toggle")!!
    assertTrue(box.top >= layout.soundGroup.top && box.bottom <= layout.soundGroup.bottom)
    assertEquals("sound_toggle", layout.hitButton((box.left + box.right) / 2f, (box.top + box.bottom) / 2f))
    assertEquals(0f, layout.maxScroll)
    assertTrue(computeRemoteLayout(411f, 845f).maxScroll > 0f)
  }

  @Test
  fun previewViewportFollowsScrollAndClampsToContent() {
    val layout = computeRemoteLayout(411f, 300f)
    assertTrue(layout.maxScroll > 0f)
    assertEquals(layout.preview, previewViewport(layout, 0f))
    val offset = 40f
    val scrolled = previewViewport(layout, offset)
    assertEquals(layout.preview.left, scrolled.left, 0.001f)
    assertEquals(layout.preview.right, scrolled.right, 0.001f)
    assertEquals(layout.preview.top - offset, scrolled.top, 0.001f)
    assertEquals(layout.preview.bottom - offset, scrolled.bottom, 0.001f)
    val clamped = previewViewport(layout, 10_000f)
    assertEquals(layout.preview.top - layout.maxScroll, clamped.top, 0.001f)
    assertEquals(layout.preview, previewViewport(layout, -25f))
  }

  @Test
  fun everyButtonCenterHitsItsOwnId() {
    val layout = computeRemoteLayout(411f, 845f)
    for (id in expectedIds) {
      val box = layout.button(id)!!
      val x = (box.left + box.right) / 2f
      val y = (box.top + box.bottom) / 2f
      assertEquals(id, layout.hitButton(x, y))
    }
    assertNull(layout.hitButton(0f, 0f))
    assertNull(layout.hitButton(411f, 845f))
    assertNull(layout.hitButton(layout.preview.centerX(), layout.preview.centerY()))
    assertNull(layout.hitButton(layout.slider.centerX(), layout.slider.centerY()))
    assertNull(layout.hitButton(layout.hostField.centerX(), layout.hostField.centerY()))
  }

  @Test
  fun layoutAdaptsToFakerViewportsWithoutOverlap() {
    repeat(6) {
      val width = faker.random.nextInt(320..700).toFloat()
      val height = faker.random.nextInt(480..1400).toFloat()
      val layout = computeRemoteLayout(width, height)
      assertTrue("width $width box left ${layout.header.left}", layout.header.left >= 0f)
      assertTrue(layout.header.right <= width + 0.01f)
      assertTrue(kotlin.math.abs(layout.header.width - layout.preview.width) <= 0.01f)
      val ratio = layout.preview.width / layout.preview.height
      assertTrue(kotlin.math.abs(ratio - 16f / 9f) <= 0.001f)
      assertTrue(layout.slider.left >= layout.volumeGroup.left)
      assertTrue(layout.slider.right <= layout.volumeGroup.right)
      assertTrue(kotlin.math.abs(layout.header.right - layout.button("save")!!.right) <= 0.01f)
      assertTrue(kotlin.math.abs((layout.hostField.right + 8f) - layout.button("save")!!.left) <= 0.01f)
      val boxes = layout.buttons.values.toList()
      for (i in boxes.indices) {
        val a = boxes[i]
        assertTrue("button $i fora da largura $width", a.left >= 0f && a.right <= width + 0.01f)
        for (j in i + 1 until boxes.size) {
          val b = boxes[j]
          val overlapX = minOf(a.right, b.right) - maxOf(a.left, b.left)
          val overlapY = minOf(a.bottom, b.bottom) - maxOf(a.top, b.top)
          assertTrue("overlap ${a.width}x${b.height} em $width", overlapX <= 0.01f || overlapY <= 0.01f)
        }
        assertTrue(layout.padGroup.contains(a.centerX(), a.centerY()) || a == layout.button("save"))
      }
      assertTrue(layout.contentHeight >= layout.hint.bottom)
      assertEquals(0f, layout.scrollFor(-30f))
      assertEquals(layout.maxScroll, layout.scrollFor(99999f))
    }
  }

  @Test
  fun shortViewportScrollsWithinContent() {
    val layout = computeRemoteLayout(360f, 300f)
    assertTrue(layout.maxScroll > 0f)
    assertTrue(kotlin.math.abs((layout.contentHeight - 300f) - layout.maxScroll) <= 0.01f)
  }

  @Test
  fun sliderTrackMapsEndsToVolumeBounds() {
    val layout = computeRemoteLayout(411f, 845f)
    assertEquals(VOLUME_MIN, volumeIndexAtX(layout.slider.left, layout.slider.left, layout.slider.right))
    assertEquals(VOLUME_MAX, volumeIndexAtX(layout.slider.right, layout.slider.left, layout.slider.right))
  }
}

private fun LayoutBox.centerX(): Float = (left + right) / 2f

private fun LayoutBox.centerY(): Float = (top + bottom) / 2f
