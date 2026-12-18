package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeLaunchTest {
  private val faker = seededFaker()

  @Test
  fun launchUsesTermuxBashInHy300RemotoWorkdir() {
    val launch = bridgeLaunch()
    assertEquals("/data/data/com.termux/files/usr/bin/bash", launch.path)
    assertEquals(HY300_REMOTO_WORKDIR, launch.workdir)
    assertEquals("-c", launch.arguments.first())
    assertEquals(2, launch.arguments.size)
    assertEquals("http://127.0.0.1:18770", BRIDGE_LOOPBACK_URL)
  }

  @Test
  fun scriptOnlyStartsBridgeWhenPortIsDown() {
    val workdir = "/data/data/com.termux/files/home/Projetos/${faker.randomAlpha()}"
    val script = bridgeLaunch(workdir).arguments[1]
    assertTrue(script.contains("curl -fsS -m 1 http://127.0.0.1:18770/"))
    assertTrue(script.contains("then exit 0; fi"))
    assertTrue(script.contains("setsid"))
    assertTrue(script.contains("/usr/bin/node $workdir/scripts/remoto-web/start.mjs"))
    assertTrue(script.contains("--bind 127.0.0.1 --port 18770"))
    assertTrue(script.endsWith("</dev/null >/dev/null 2>&1 &"))
  }

  @Test
  fun retryGateAllowsFirstAttemptThrottlesAndResets() {
    val gate = RetryGate(BRIDGE_START_RETRY_MS)
    val base = faker.random.nextInt(1_000, 50_000).toLong()
    assertTrue(gate.allow(base))
    assertFalse(gate.allow(base + 1))
    assertFalse(gate.allow(base + BRIDGE_START_RETRY_MS - 1))
    assertTrue(gate.allow(base + BRIDGE_START_RETRY_MS))
    assertFalse(gate.allow(base + BRIDGE_START_RETRY_MS + 10))
    assertTrue(gate.allow(base + 2 * BRIDGE_START_RETRY_MS + 10))
    gate.reset()
    assertTrue(gate.allow(base + 2 * BRIDGE_START_RETRY_MS + 11))
  }
}
