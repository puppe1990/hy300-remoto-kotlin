package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TapTest {
  private val faker = seededFaker()

  @Test
  fun centerClickHitsCenterPixel() {
    val preview = PreviewBox(HY300_SCREEN.width.toFloat(), HY300_SCREEN.height.toFloat())
    val hit = mapTap(preview.width / 2f, preview.height / 2f, preview, HY300_SCREEN)
    assertEquals(PixelPoint(640, 360), hit)
  }

  @Test
  fun originMapsToZeroZero() {
    val w = faker.random.nextInt(320..1920)
    val h = faker.random.nextInt(180..1080)
    val screen = ScreenSize(w, h)
    assertEquals(PixelPoint(0, 0), mapTap(0f, 0f, PreviewBox(w.toFloat(), h.toFloat()), screen))
  }

  @Test
  fun topAndSideLetterboxReturnsNull() {
    assertNull(mapTap(640f, 10f, PreviewBox(1280f, 900f), HY300_SCREEN))
    assertNull(mapTap(10f, 360f, PreviewBox(1600f, 720f), HY300_SCREEN))
    assertNull(mapTap(10f, 10f, PreviewBox(0f, 720f), HY300_SCREEN))
    assertNull(mapTap(10f, 10f, PreviewBox(1280f, 720f), ScreenSize(0, 0)))
  }

  @Test
  fun cornerSaturatesAtLastPixel() {
    val hit = mapTap(1280f, 720f, PreviewBox(1280f, 720f), HY300_SCREEN)
    assertEquals(PixelPoint(1279, 719), hit)
  }

  @Test
  fun scaledPreviewMapsInsideContentOnly() {
    val preview = PreviewBox(400f, 300f)
    val inside = mapTap(200f, 150f, preview, HY300_SCREEN)
    assertEquals(PixelPoint(640, 360), inside)
    val letterboxTop = mapTap(200f, 10f, preview, HY300_SCREEN)
    assertNull(letterboxTop)
  }

  @Test
  fun onlyPrimaryPointerTriggersTap() {
    assertTrue(previewPointerIsPrimary(0))
    val other = faker.random.nextInt(1..8)
    assertFalse(previewPointerIsPrimary(other))
  }
}
