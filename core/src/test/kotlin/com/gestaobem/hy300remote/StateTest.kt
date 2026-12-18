package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StateTest {
  private val faker = seededFaker()

  @Test
  fun defaultsMirrorTheWebRemote() {
    val state = RemoteState()
    assertEquals(DEFAULT_HOST, state.host)
    assertEquals(StatusKind.CONNECTING, state.status)
    assertEquals(10, state.volume)
    assertEquals(BRIGHTNESS_DEFAULT, state.brightness)
    assertEquals(false, state.mouseOn)
    assertNull(state.previewDataUrl)
    assertEquals(HY300_SCREEN, state.screen)
    assertEquals("conectando…", state.statusText())
    assertFalse(state.mouseOn)
    assertFalse(state.soundOn)
    assertFalse(state.liveVideo)
    assertTrue(state.previewOn)
  }

  @Test
  fun soundToggleIsIndependentFromPreviewAndDefaultsOff() {
    val base = RemoteState()
    val on = base.toggleSound()
    assertTrue(on.soundOn)
    assertTrue(on.previewOn)
    assertTrue(on.togglePreview().soundOn)
    assertFalse(on.toggleSound().soundOn)
    val picked = base.withVolume(3).withSound(true)
    assertTrue(picked.soundOn)
    assertEquals(3, picked.volume)
    assertFalse(picked.withSound(false).soundOn)
  }

  @Test
  fun previewToggleFlipsWithoutDroppingState() {
    val base = RemoteState().withVolume(4).withBrightness(65).withLiveVideo(true)
    val off = base.togglePreview()
    assertFalse(off.previewOn)
    assertEquals(4, off.volume)
    assertEquals(65, off.brightness)
    assertTrue(off.togglePreview().previewOn)
    assertFalse(base.withPreview(false).previewOn)
    assertTrue(base.withPreview(false).withPreview(true).previewOn)
  }

  @Test
  fun liveVideoFlagTogglesWithoutDroppingOtherState() {
    val base = RemoteState().withVolume(7).withHost("192.168.15.7:3268")
    val live = base.withLiveVideo(true)
    assertTrue(live.liveVideo)
    assertEquals(7, live.volume)
    assertEquals("192.168.15.7:3268", live.host)
    val back = live.withLiveVideo(false)
    assertFalse(back.liveVideo)
    assertEquals(base, back)
  }

  @Test
  fun frameUpdatesPreviewScreenAndPowerStatus() {
    val dataUrl = PNG_DATA_PREFIX + faker.randomAlpha()
    val w = faker.random.nextInt(640..1920)
    val h = faker.random.nextInt(360..1080)
    val onState = RemoteState().withFrame(PreviewFrame(dataUrl, w, h, "on"))
    assertEquals(dataUrl, onState.previewDataUrl)
    assertEquals(ScreenSize(w, h), onState.screen)
    assertEquals(StatusKind.CONNECTED, onState.status)
    val offState = RemoteState().withFrame(PreviewFrame(dataUrl, 0, 0, "off"))
    assertEquals(StatusKind.OFF, offState.status)
    assertEquals(HY300_SCREEN, offState.screen)
  }

  @Test
  fun failedFrameKeepsLastPreview() {
    val dataUrl = PNG_DATA_PREFIX + "keep"
    val kept = RemoteState(previewDataUrl = dataUrl).withFrame(PreviewFrame("", 1280, 720, "on"))
    assertEquals(dataUrl, kept.previewDataUrl)
  }

  @Test
  fun volumeBrightnessAndMouseTransitionsClampValues() {
    val state =
      RemoteState()
        .withVolume(99)
        .withBrightness(-10)
        .withHost("10.0.0.$faker.random.nextInt(2..250):3268")
        .withMouse(true)
    assertEquals(VOLUME_MAX, state.volume)
    assertEquals(BRIGHTNESS_MIN, state.brightness)
    assertEquals(StatusKind.CONNECTING, state.status)
    assertTrue(state.mouseOn)
    assertEquals(false, state.toggleMouse().mouseOn)
    val connecting = state.withStatus(StatusKind.CONNECTING)
    assertEquals("conectando…", connecting.statusText())
    val detail = faker.randomAlpha()
    val error = state.withStatus(StatusKind.ERROR, detail)
    assertEquals("falhou: $detail", error.statusText())
    val frame = state.withFrame(PreviewFrame(PNG_DATA_PREFIX + "x", 1280, 720, "on"))
    assertNull(frame.statusDetail)
  }
}
