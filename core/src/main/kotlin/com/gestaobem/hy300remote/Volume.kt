package com.gestaobem.hy300remote

import org.json.JSONObject
import kotlin.math.roundToInt

const val STREAM_MUSIC = 3
const val VOLUME_MIN = 0
const val VOLUME_MAX = 15

sealed class VolumeParse {
  data class Ok(
    val value: Int,
  ) : VolumeParse()

  data class Error(
    val error: String,
  ) : VolumeParse()
}

private val VOLUME_IS_PATTERN = Regex("volume is (-?\\d+)", RegexOption.IGNORE_CASE)

fun clampVolume(n: Int): Int = n.coerceIn(VOLUME_MIN, VOLUME_MAX)

fun parseVolumeGet(raw: String?): VolumeParse {
  val text = raw ?: ""
  val value =
    VOLUME_IS_PATTERN
      .find(text)
      ?.groupValues
      ?.get(1)
      ?.toIntOrNull()
  if (value == null || value < VOLUME_MIN || value > VOLUME_MAX) {
    return VolumeParse.Error("volume ${JSONObject.quote(text)}; expected volume is N in range 0–15")
  }
  return VolumeParse.Ok(value)
}

fun volumeAdjFromPad(id: String?): String? =
  when (id) {
    "vol_down" -> "lower"
    "vol_up" -> "raise"
    else -> null
  }

fun parseVolumeAdj(value: String?): String? =
  when (value) {
    "lower", "raise", "same" -> value
    else -> null
  }

fun volumeIndexAtX(
  x: Float,
  left: Float,
  right: Float,
): Int {
  if (right <= left) return VOLUME_MIN
  val fraction = ((x - left) / (right - left)).coerceIn(0f, 1f)
  return clampVolume((fraction * VOLUME_MAX).roundToInt())
}
