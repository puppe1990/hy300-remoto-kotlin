package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeTest {
  private val faker = seededFaker(20261112L)

  @Test
  fun streamMusicConstantsAndPadMapping() {
    assertEquals(3, STREAM_MUSIC)
    assertEquals(0, VOLUME_MIN)
    assertEquals(15, VOLUME_MAX)
    assertEquals("lower", volumeAdjFromPad("vol_down"))
    assertEquals("raise", volumeAdjFromPad("vol_up"))
    assertNull(volumeAdjFromPad(faker.randomAlpha()))
    assertEquals("lower", parseVolumeAdj("lower"))
    assertEquals("raise", parseVolumeAdj("raise"))
    assertEquals("same", parseVolumeAdj("same"))
    assertNull(parseVolumeAdj(faker.randomAlpha()))
  }

  @Test
  fun clampKeepsStreamMusicInZeroToFifteen() {
    assertEquals(0, clampVolume(-1))
    assertEquals(15, clampVolume(16))
    val n = faker.random.nextInt(0..15)
    assertEquals(n, clampVolume(n))
  }

  @Test
  fun parseReadsVolumeIsNFromStdout() {
    val n = faker.random.nextInt(0..15)
    assertEquals(VolumeParse.Ok(n), parseVolumeGet("[V] volume is $n in range [0..15]\n"))
  }

  @Test
  fun parseRejectsStdoutOutOfRangeAndCitesReceived() {
    val junk = faker.randomAlpha(4, 10)
    val error = parseVolumeGet(junk) as VolumeParse.Error
    assertTrue(error.error.contains(junk))
    assertTrue(error.error.contains("0–15"))
    val outOfRange = parseVolumeGet("volume is 16 in range [0..15]") as VolumeParse.Error
    assertTrue(outOfRange.error.contains("16"))
  }

  @Test
  fun sliderIndexMapsTrackEndsToZeroAndFifteen() {
    assertEquals(0, volumeIndexAtX(0f, 0f, 300f))
    assertEquals(15, volumeIndexAtX(300f, 0f, 300f))
    assertEquals(8, volumeIndexAtX(150f, 0f, 300f))
    assertEquals(0, volumeIndexAtX(-40f, 0f, 300f))
    assertEquals(15, volumeIndexAtX(999f, 0f, 300f))
    assertEquals(0, volumeIndexAtX(10f, 10f, 10f))
    val left = faker.random.nextInt(10..100).toFloat()
    val right = left + faker.random.nextInt(100..400)
    val x = faker.random.nextFloat() * (right - left) + left
    val index = volumeIndexAtX(x, left, right)
    assertTrue(index in 0..15)
  }
}
