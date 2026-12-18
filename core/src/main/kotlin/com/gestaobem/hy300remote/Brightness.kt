package com.gestaobem.hy300remote

import org.json.JSONObject

const val BRIGHTNESS_PROP = "persist.vendor.brightness.main"
const val BRIGHTNESS_MIN = 0
const val BRIGHTNESS_MAX = 100
const val BRIGHTNESS_STEP = 5
const val BRIGHTNESS_DEFAULT = 50

private val BRIGHTNESS_PATTERN = Regex("^-?\\d+$")

sealed class BrightnessParse {
  data class Ok(
    val value: Int,
  ) : BrightnessParse()

  data class Error(
    val error: String,
  ) : BrightnessParse()
}

fun clampBrightness(n: Int): Int = n.coerceIn(BRIGHTNESS_MIN, BRIGHTNESS_MAX)

fun parseBrightness(raw: String?): BrightnessParse {
  val text = (raw ?: "").trim()
  if (text.isEmpty()) return BrightnessParse.Ok(BRIGHTNESS_DEFAULT)
  val value = if (BRIGHTNESS_PATTERN.matches(text)) text.toIntOrNull() else null
  if (value == null || value < BRIGHTNESS_MIN || value > BRIGHTNESS_MAX) {
    return BrightnessParse.Error("brilho ${JSONObject.quote(raw ?: "")}; expected inteiro 0–100")
  }
  return BrightnessParse.Ok(value)
}

fun nudgeBrightness(
  current: Int,
  delta: Int,
): Int = clampBrightness(current + delta)

fun brightnessPadFromId(id: String?): String? = if (id == "bright_down" || id == "bright_up") id else null

fun brightnessDeltaFromPad(id: String?): Int? =
  when (brightnessPadFromId(id)) {
    "bright_down" -> -BRIGHTNESS_STEP
    "bright_up" -> BRIGHTNESS_STEP
    else -> null
  }
