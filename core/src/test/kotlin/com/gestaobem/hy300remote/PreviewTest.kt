package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreviewTest {
  private val faker = seededFaker()

  @Test
  fun previewRunsAtTwoFramesPerSecond() {
    assertEquals(500L, PREVIEW_INTERVAL_MS)
    assertEquals("data:image/png;base64,", PNG_DATA_PREFIX)
  }

  @Test
  fun statusCopyIsPortuguese() {
    assertEquals("conectando…", statusCopy(StatusKind.CONNECTING))
    assertEquals("ligado", statusCopy(StatusKind.CONNECTED))
    assertEquals("sem conexão", statusCopy(StatusKind.DISCONNECTED))
    assertEquals("desligado", statusCopy(StatusKind.OFF))
    assertEquals("falhou: erro desconhecido", statusCopy(StatusKind.ERROR))
    assertEquals("falhou: erro desconhecido", statusCopy(StatusKind.ERROR, "  "))
    val detail = faker.randomAlpha()
    assertEquals("falhou: $detail", statusCopy(StatusKind.ERROR, detail))
  }

  @Test
  fun previewSizeFallsBackToHy300WhenMissing() {
    assertEquals(ScreenSize(1280, 720), previewSize(0, 0))
    assertEquals(ScreenSize(1280, 720), previewSize(-5, 720))
    val w = faker.random.nextInt(640..1920)
    val h = faker.random.nextInt(360..1080)
    assertEquals(ScreenSize(w, h), previewSize(w, h))
  }

  @Test
  fun dataUrlPayloadRequiresPngPrefix() {
    val payload = faker.randomAlpha()
    assertEquals(payload, dataUrlPayload(PNG_DATA_PREFIX + payload))
    assertNull(dataUrlPayload("data:image/jpeg;base64,$payload"))
    assertNull(dataUrlPayload(PNG_DATA_PREFIX))
    assertNull(dataUrlPayload(null))
    assertNull(dataUrlPayload(""))
  }
}
