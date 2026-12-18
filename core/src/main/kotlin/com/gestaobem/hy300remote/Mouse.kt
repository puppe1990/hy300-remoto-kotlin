package com.gestaobem.hy300remote

const val MOUSE_COALESCE_MS = 50L

enum class MouseAction {
  MOVE,
  DOWN,
  UP,
}

data class MouseEvent(
  val action: MouseAction,
  val x: Int,
  val y: Int,
)

fun parseMouseAction(value: String?): MouseAction? =
  when (value) {
    "MOVE" -> MouseAction.MOVE
    "DOWN" -> MouseAction.DOWN
    "UP" -> MouseAction.UP
    else -> null
  }

fun invalidMouseAction(value: String?): String = "ação mouse $value não é MOVE|DOWN|UP"

fun shouldSkipDuplicateMove(
  last: MouseEvent?,
  next: MouseEvent,
): Boolean {
  if (next.action != MouseAction.MOVE || last == null) return false
  return last.x == next.x && last.y == next.y
}

fun toggleMouseMode(on: Boolean): Boolean = !on
