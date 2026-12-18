package com.gestaobem.hy300remote

import kotlin.math.abs
import kotlin.math.roundToInt

const val SWIPE_COALESCE_MS = 50L
const val SWIPE_DURATION_MS = 200
const val SWIPE_MIN_TRAVEL = 120
const val SWIPE_MAX_TRAVEL = 240

data class SwipePlan(
  val x1: Int,
  val y1: Int,
  val x2: Int,
  val y2: Int,
  val durationMs: Int,
)

fun normalizeWheelDelta(
  deltaY: Float,
  deltaMode: Int,
): Float? =
  when (deltaMode) {
    0 -> deltaY
    1 -> deltaY * 16f
    2 -> deltaY * 400f
    else -> null
  }

fun swipeTravel(absNormalizedDelta: Float): Int {
  val raw = (abs(absNormalizedDelta) * 4f).roundToInt()
  return raw.coerceIn(SWIPE_MIN_TRAVEL, SWIPE_MAX_TRAVEL)
}

fun wheelToSwipe(
  normalizedDeltaY: Float,
  origin: PixelPoint?,
  screen: ScreenSize,
): SwipePlan? {
  if (origin == null) return null
  if (!normalizedDeltaY.isFinite() || normalizedDeltaY == 0f) return null
  if (screen.width <= 0 || screen.height <= 0) return null
  val travel = swipeTravel(abs(normalizedDeltaY))
  val direction = if (normalizedDeltaY > 0f) -1 else 1
  val y2 = (origin.y + direction * travel).coerceIn(0, screen.height - 1)
  if (y2 == origin.y) return null
  return SwipePlan(origin.x, origin.y, origin.x, y2, SWIPE_DURATION_MS)
}
