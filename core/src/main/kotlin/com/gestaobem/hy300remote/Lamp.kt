package com.gestaobem.hy300remote

import org.json.JSONObject

const val LAMP_EN_PATH = "/sys/class/leds/Lcd_en/brightness"
const val LAMP_POWER_PATH = "/sys/class/leds/Lcd_power/brightness"
const val LAMP_ON_VALUE = 255
const val LAMP_OFF_VALUE = 0
const val POWER_LED_RED_PATH = "/sys/class/leds/red/brightness"
const val POWER_LED_GREEN_PATH = "/sys/class/leds/green/brightness"
const val POWER_LED_RED_TRIGGER = "/sys/class/leds/red/trigger"
const val POWER_LED_GREEN_TRIGGER = "/sys/class/leds/green/trigger"

private val LAMP_DIGITS = Regex("^\\d+$")

sealed class LampParse {
  data class Ok(
    val on: Boolean,
  ) : LampParse()

  data class Error(
    val error: String,
  ) : LampParse()
}

fun powerLedRed(on: Boolean): Int = if (on) LAMP_OFF_VALUE else LAMP_ON_VALUE

fun powerLedGreen(on: Boolean): Int = if (on) LAMP_ON_VALUE else LAMP_OFF_VALUE

fun parseLamp(raw: String?): LampParse {
  val text = (raw ?: "").trim()
  if (text.isEmpty()) return LampParse.Ok(false)
  if (!LAMP_DIGITS.matches(text)) {
    return LampParse.Error("brilho da tela ${JSONObject.quote(raw ?: "")} não é 0 ou 255")
  }
  return LampParse.Ok(text.trimStart('0').isNotEmpty())
}

fun lampPadFromId(id: String?): String? = if (id == "lamp_on" || id == "lamp_off") id else null

fun lampOnFromPad(id: String?): Boolean? =
  when (lampPadFromId(id)) {
    "lamp_on" -> true
    "lamp_off" -> false
    else -> null
  }
