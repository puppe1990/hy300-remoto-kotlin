package com.gestaobem.hy300remote

sealed class RemoteIntent {
  data class Key(
    val code: Int,
  ) : RemoteIntent()

  data class VolumeAdj(
    val adj: String,
  ) : RemoteIntent()

  data class BrightnessDelta(
    val delta: Int,
  ) : RemoteIntent()

  data class Lamp(
    val on: Boolean,
  ) : RemoteIntent()

  object Home : RemoteIntent()

  object TogglePower : RemoteIntent()
}

fun intentForPad(id: String?): RemoteIntent? {
  if (id == null) return null
  return when (id) {
    "home" -> RemoteIntent.Home
    "power" -> RemoteIntent.TogglePower
    "vol_up", "vol_down" -> volumeAdjFromPad(id)?.let { RemoteIntent.VolumeAdj(it) }
    "bright_up", "bright_down" -> brightnessDeltaFromPad(id)?.let { RemoteIntent.BrightnessDelta(it) }
    "lamp_on", "lamp_off" -> lampOnFromPad(id)?.let { RemoteIntent.Lamp(it) }
    else -> Keys.keycode(id)?.let { RemoteIntent.Key(it) }
  }
}
