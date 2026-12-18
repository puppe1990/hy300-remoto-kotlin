package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LampTest {
  private val faker = seededFaker(20261112L)

  @Test
  fun gpioPathsAndOnOffValues() {
    assertEquals("/sys/class/leds/Lcd_en/brightness", LAMP_EN_PATH)
    assertEquals("/sys/class/leds/Lcd_power/brightness", LAMP_POWER_PATH)
    assertEquals(255, LAMP_ON_VALUE)
    assertEquals(0, LAMP_OFF_VALUE)
    assertEquals(LampParse.Ok(true), parseLamp("255\n"))
    assertEquals(LampParse.Ok(false), parseLamp("0"))
    assertEquals(LampParse.Ok(false), parseLamp(""))
    assertEquals(LampParse.Ok(true), parseLamp("999999999999999999999"))
  }

  @Test
  fun powerLedIsGreenOnAndRedOff() {
    assertEquals("/sys/class/leds/red/brightness", POWER_LED_RED_PATH)
    assertEquals("/sys/class/leds/green/brightness", POWER_LED_GREEN_PATH)
    assertEquals("/sys/class/leds/red/trigger", POWER_LED_RED_TRIGGER)
    assertEquals("/sys/class/leds/green/trigger", POWER_LED_GREEN_TRIGGER)
    assertEquals(0, powerLedRed(true))
    assertEquals(255, powerLedGreen(true))
    assertEquals(255, powerLedRed(false))
    assertEquals(0, powerLedGreen(false))
    assertTrue(powerLedRed(!faker.random.nextBoolean()) > 0)
  }

  @Test
  fun parseRejectsGarbageAndCitesValue() {
    val junk = "abc${faker.random.nextInt(1..999)}"
    val got = parseLamp(junk) as LampParse.Error
    assertTrue(got.error.contains(junk))
    assertTrue(got.error.contains("0 ou 255"))
  }

  @Test
  fun lampPadOnOff() {
    assertEquals("lamp_on", lampPadFromId("lamp_on"))
    assertEquals("lamp_off", lampPadFromId("lamp_off"))
    assertEquals(true, lampOnFromPad("lamp_on"))
    assertEquals(false, lampOnFromPad("lamp_off"))
    val junk = faker.randomAlpha()
    assertNull(lampPadFromId(junk))
    assertNull(lampOnFromPad(junk))
  }
}
