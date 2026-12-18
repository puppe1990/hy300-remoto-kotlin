package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IntentTest {
  private val faker = seededFaker()

  @Test
  fun dpadAndMediaKeysBecomeAospKeycodes() {
    assertEquals(RemoteIntent.Key(19), intentForPad("up"))
    assertEquals(RemoteIntent.Key(20), intentForPad("down"))
    assertEquals(RemoteIntent.Key(21), intentForPad("left"))
    assertEquals(RemoteIntent.Key(22), intentForPad("right"))
    assertEquals(RemoteIntent.Key(23), intentForPad("ok"))
    assertEquals(RemoteIntent.Key(4), intentForPad("back"))
    assertEquals(RemoteIntent.Key(164), intentForPad("mute"))
    assertEquals(RemoteIntent.Key(89), intentForPad("rew"))
    assertEquals(RemoteIntent.Key(90), intentForPad("ff"))
  }

  @Test
  fun playerKeysUseMediaKeycodes() {
    assertEquals(RemoteIntent.Key(85), intentForPad("play_pause"))
    assertEquals(RemoteIntent.Key(86), intentForPad("stop"))
    assertEquals(RemoteIntent.Key(87), intentForPad("next"))
    assertEquals(RemoteIntent.Key(88), intentForPad("prev"))
    assertEquals(RemoteIntent.Key(47), intentForPad("speed"))
  }

  @Test
  fun homePowerVolumeBrightnessAndLampUseTheirOwnCommands() {
    assertEquals(RemoteIntent.Home, intentForPad("home"))
    assertEquals(RemoteIntent.TogglePower, intentForPad("power"))
    assertEquals(RemoteIntent.VolumeAdj("raise"), intentForPad("vol_up"))
    assertEquals(RemoteIntent.VolumeAdj("lower"), intentForPad("vol_down"))
    assertEquals(RemoteIntent.BrightnessDelta(5), intentForPad("bright_up"))
    assertEquals(RemoteIntent.BrightnessDelta(-5), intentForPad("bright_down"))
    assertEquals(RemoteIntent.Lamp(true), intentForPad("lamp_on"))
    assertEquals(RemoteIntent.Lamp(false), intentForPad("lamp_off"))
  }

  @Test
  fun unknownPadReturnsNull() {
    assertNull(intentForPad(faker.randomAlpha()))
    assertNull(intentForPad(""))
    assertNull(intentForPad(null))
  }
}
