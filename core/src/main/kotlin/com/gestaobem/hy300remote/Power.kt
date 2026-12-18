package com.gestaobem.hy300remote

const val POWER_OFF_FOCUS = "GlobalActions"
const val POWER_DIALOG_TAP_X = 640
const val POWER_DIALOG_TAP_Y = 80

fun powerFromWindowDump(raw: String?): String {
  val text = raw ?: ""
  val focusLine = text.lineSequence().firstOrNull { it.contains("mCurrentFocus=") }
  if (focusLine == null) return "on"
  return if (focusLine.contains(POWER_OFF_FOCUS)) "off" else "on"
}

fun combinePower(
  focus: String,
  lampOn: Boolean,
): String = if (focus == "off" || !lampOn) "off" else "on"

fun nextPower(
  focus: String,
  lampOn: Boolean,
): String = if (combinePower(focus, lampOn) == "on") "off" else "on"

fun shouldDismissPowerDialog(focus: String): Boolean = focus == "off"
