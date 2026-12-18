package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SwipeTest {
  private val faker = seededFaker()

  @Test
  fun wheelDeltaModesNormalizeToPixels() {
    assertEquals(2f, normalizeWheelDelta(2f, 0))
    assertEquals(32f, normalizeWheelDelta(2f, 1))
    assertEquals(800f, normalizeWheelDelta(2f, 2))
    assertNull(normalizeWheelDelta(2f, 7))
  }

  @Test
  fun swipeTravelSaturatesBetweenMinAndMax() {
    assertEquals(120, swipeTravel(4f))
    assertEquals(120, swipeTravel(0f))
    assertEquals(240, swipeTravel(1000f))
    assertEquals(200, swipeTravel(50f))
    assertEquals(SWIPE_MIN_TRAVEL, SWIPE_MIN_TRAVEL)
    assertEquals(SWIPE_MAX_TRAVEL, SWIPE_MAX_TRAVEL)
  }

  @Test
  fun wheelScrollDownMovesFingerUp() {
    val origin = PixelPoint(640, 360)
    val plan = wheelToSwipe(30f, origin, HY300_SCREEN)
    assertEquals(SwipePlan(640, 360, 640, 240, SWIPE_DURATION_MS), plan)
    val up = wheelToSwipe(-30f, origin, HY300_SCREEN)
    assertEquals(SwipePlan(640, 360, 640, 480, SWIPE_DURATION_MS), up)
  }

  @Test
  fun swipeClampsAtScreenEdgeAndSkipsNoops() {
    val atBottom = PixelPoint(faker.random.nextInt(0..1279), 719)
    assertNull(wheelToSwipe(-30f, atBottom, HY300_SCREEN))
    val atTop = PixelPoint(640, 0)
    assertNull(wheelToSwipe(30f, atTop, HY300_SCREEN))
    assertNull(wheelToSwipe(0f, PixelPoint(1, 1), HY300_SCREEN))
    assertNull(wheelToSwipe(30f, null, HY300_SCREEN))
    assertNull(wheelToSwipe(30f, PixelPoint(1, 1), ScreenSize(0, 0)))
  }

  @Test
  fun inFlightLockOnlyAcquiresOnce() {
    val lock = InFlightLock()
    assertEquals(true, lock.tryAcquire())
    assertEquals(false, lock.tryAcquire())
    lock.release()
    assertEquals(true, lock.tryAcquire())
    lock.release()
  }
}
