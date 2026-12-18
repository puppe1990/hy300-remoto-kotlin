package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MouseTest {
  private val faker = seededFaker()

  @Test
  fun mouseActionsAreUppercaseCliTokens() {
    assertEquals(MouseAction.MOVE, parseMouseAction("MOVE"))
    assertEquals(MouseAction.DOWN, parseMouseAction("DOWN"))
    assertEquals(MouseAction.UP, parseMouseAction("UP"))
    assertNull(parseMouseAction("move"))
    assertNull(parseMouseAction("HOVER"))
    assertNull(parseMouseAction(""))
    assertNull(parseMouseAction(null))
  }

  @Test
  fun invalidActionMessageCitesReceivedAndExpected() {
    val value = faker.randomAlpha()
    val message = invalidMouseAction(value)
    assertTrue(message.contains(value))
    assertTrue(message.contains("MOVE|DOWN|UP"))
  }

  @Test
  fun duplicateMoveAtSamePixelIsSkipped() {
    val x = faker.random.nextInt(0..1279)
    val y = faker.random.nextInt(0..719)
    val last = MouseEvent(MouseAction.MOVE, x, y)
    assertTrue(shouldSkipDuplicateMove(last, MouseEvent(MouseAction.MOVE, x, y)))
    assertFalse(shouldSkipDuplicateMove(last, MouseEvent(MouseAction.MOVE, x + 1, y)))
    assertFalse(shouldSkipDuplicateMove(last, MouseEvent(MouseAction.DOWN, x, y)))
    assertFalse(shouldSkipDuplicateMove(last, MouseEvent(MouseAction.UP, x, y)))
    assertFalse(shouldSkipDuplicateMove(null, MouseEvent(MouseAction.MOVE, x, y)))
  }

  @Test
  fun coalesceConstantAndToggle() {
    assertEquals(50L, MOUSE_COALESCE_MS)
    assertTrue(toggleMouseMode(false))
    assertFalse(toggleMouseMode(true))
  }
}
