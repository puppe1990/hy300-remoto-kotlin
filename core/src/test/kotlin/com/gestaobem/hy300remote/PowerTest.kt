package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerTest {
  private val faker = seededFaker(20261112L)

  @Test
  fun globalActionsFocusIsStandbyNotDeadSoc() {
    assertEquals("GlobalActions", POWER_OFF_FOCUS)
    val dump =
      "  mCurrentFocus=Window{c85f1b1 u0 LegacyGlobalActions}\n" +
        "  mFocusedApp=ActivityRecord{dc5603d u0 com.bozee.usbdisplay/.StartupActivity t220}"
    assertEquals("off", powerFromWindowDump(dump))
  }

  @Test
  fun foregroundAppIsOn() {
    val pkg = faker.internet.domain().substringBefore('.')
    val dump = "  mCurrentFocus=Window{ac9b6f0 u0 com.$pkg.usbdisplay/com.$pkg.MainActivity}"
    assertEquals("on", powerFromWindowDump(dump))
  }

  @Test
  fun emptyOrMissingFocusDumpDoesNotInventOff() {
    assertEquals("on", powerFromWindowDump(""))
    assertEquals("on", powerFromWindowDump(faker.string.letterify("???????? ??????????")))
    assertEquals("on", powerFromWindowDump(null))
  }

  @Test
  fun clearedOrDialogPowerCombinesToOff() {
    assertEquals("on", combinePower("on", true))
    assertEquals("off", combinePower("off", true))
    assertEquals("off", combinePower("on", false))
    assertEquals("off", combinePower("off", false))
  }

  @Test
  fun powerTogglesAndDismissesOnlyDialog() {
    assertEquals("off", nextPower("on", true))
    assertEquals("on", nextPower("off", true))
    assertTrue(shouldDismissPowerDialog("off"))
    assertFalse(shouldDismissPowerDialog("on"))
    assertEquals(640, POWER_DIALOG_TAP_X)
    assertEquals(80, POWER_DIALOG_TAP_Y)
  }
}
