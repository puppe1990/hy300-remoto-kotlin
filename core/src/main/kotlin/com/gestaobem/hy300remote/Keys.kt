package com.gestaobem.hy300remote

object Keys {
  val KEYCODES: Map<String, Int> =
    mapOf(
      "up" to 19,
      "down" to 20,
      "left" to 21,
      "right" to 22,
      "ok" to 23,
      "back" to 4,
      "home" to 3,
      "vol_up" to 24,
      "vol_down" to 25,
      "mute" to 164,
      "power" to 26,
      "rew" to 89,
      "ff" to 90,
    )

  private val EVENT_TO_PAD: Map<String, String> =
    mapOf(
      "ArrowUp" to "up",
      "ArrowDown" to "down",
      "ArrowLeft" to "left",
      "ArrowRight" to "right",
      "Enter" to "ok",
      "NumpadEnter" to "ok",
      "Escape" to "back",
      "KeyH" to "home",
      "Equal" to "vol_up",
      "NumpadAdd" to "vol_up",
      "Minus" to "vol_down",
      "NumpadSubtract" to "vol_down",
      "KeyM" to "mute",
      "BracketLeft" to "rew",
      "BracketRight" to "ff",
    )

  fun fromPad(id: String?): String? = if (id != null && KEYCODES.containsKey(id)) id else null

  fun keycode(id: String?): Int? = fromPad(id)?.let { KEYCODES[it] }

  fun fromEventCode(code: String?): String? = EVENT_TO_PAD[code]
}
