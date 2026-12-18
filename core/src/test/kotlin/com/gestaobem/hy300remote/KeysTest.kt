package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class KeysTest {
  private val faker = seededFaker()

  @Test
  fun padIdsMatchAospKeycodes() {
    assertEquals(19, Keys.keycode("up"))
    assertEquals(20, Keys.keycode("down"))
    assertEquals(21, Keys.keycode("left"))
    assertEquals(22, Keys.keycode("right"))
    assertEquals(23, Keys.keycode("ok"))
    assertEquals(4, Keys.keycode("back"))
    assertEquals(3, Keys.keycode("home"))
    assertEquals(24, Keys.keycode("vol_up"))
    assertEquals(25, Keys.keycode("vol_down"))
    assertEquals(164, Keys.keycode("mute"))
    assertEquals(26, Keys.keycode("power"))
    assertEquals(89, Keys.keycode("rew"))
    assertEquals(90, Keys.keycode("ff"))
  }

  @Test
  fun eventCodesMapToTheSamePad() {
    assertEquals("up", Keys.fromEventCode("ArrowUp"))
    assertEquals("ok", Keys.fromEventCode("Enter"))
    assertEquals("ok", Keys.fromEventCode("NumpadEnter"))
    assertEquals("back", Keys.fromEventCode("Escape"))
    assertEquals("home", Keys.fromEventCode("KeyH"))
    assertEquals("vol_up", Keys.fromEventCode("Equal"))
    assertEquals("vol_down", Keys.fromEventCode("Minus"))
    assertEquals("mute", Keys.fromEventCode("KeyM"))
    assertEquals("rew", Keys.fromEventCode("BracketLeft"))
    assertEquals("ff", Keys.fromEventCode("BracketRight"))
  }

  @Test
  fun unknownPadAndCodeAreIgnored() {
    val junk = faker.randomAlpha()
    assertNull(Keys.fromPad(junk))
    assertNull(Keys.keycode(junk))
    assertNull(Keys.fromEventCode(junk))
    assertNull(Keys.fromPad(null))
    assertNull(Keys.keycode(null))
  }
}
