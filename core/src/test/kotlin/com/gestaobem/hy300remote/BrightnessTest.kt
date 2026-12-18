package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrightnessTest {
  private val faker = seededFaker(20261111L)

  @Test
  fun txcxBrightnessConstants() {
    assertEquals("persist.vendor.brightness.main", BRIGHTNESS_PROP)
    assertEquals(0, BRIGHTNESS_MIN)
    assertEquals(100, BRIGHTNESS_MAX)
    assertEquals(5, BRIGHTNESS_STEP)
    assertEquals(50, BRIGHTNESS_DEFAULT)
  }

  @Test
  fun parseReadsIntegerAndBlankFallsBackToDefault() {
    val n = faker.random.nextInt(0..100)
    assertEquals(BrightnessParse.Ok(n), parseBrightness("$n\n"))
    assertEquals(BrightnessParse.Ok(BRIGHTNESS_DEFAULT), parseBrightness(""))
    assertEquals(BrightnessParse.Ok(BRIGHTNESS_DEFAULT), parseBrightness("  "))
  }

  @Test
  fun parseRejectsJunkAndCitesValue() {
    val junk = faker.randomAlpha(4, 10)
    val error = parseBrightness(junk) as BrightnessParse.Error
    assertTrue(error.error.contains(junk))
    assertTrue(error.error.contains("0–100"))
    val negative = parseBrightness("-1") as BrightnessParse.Error
    assertTrue(negative.error.contains("-1"))
    val tooHigh = parseBrightness("101") as BrightnessParse.Error
    assertTrue(tooHigh.error.contains("101"))
  }

  @Test
  fun nudgeSaturatesAtZeroAndHundred() {
    assertEquals(0, nudgeBrightness(0, -BRIGHTNESS_STEP))
    assertEquals(100, nudgeBrightness(100, BRIGHTNESS_STEP))
    assertEquals(52, nudgeBrightness(47, BRIGHTNESS_STEP))
    assertEquals(0, clampBrightness(-3))
    assertEquals(100, clampBrightness(140))
    val current = faker.random.nextInt(0..100)
    assertEquals(current, clampBrightness(current))
  }

  @Test
  fun padMapsToStepDelta() {
    assertEquals("bright_down", brightnessPadFromId("bright_down"))
    assertEquals("bright_up", brightnessPadFromId("bright_up"))
    assertEquals(-BRIGHTNESS_STEP, brightnessDeltaFromPad("bright_down"))
    assertEquals(BRIGHTNESS_STEP, brightnessDeltaFromPad("bright_up"))
    val junk = faker.randomAlpha()
    assertNull(brightnessPadFromId(junk))
    assertNull(brightnessDeltaFromPad(junk))
  }
}
