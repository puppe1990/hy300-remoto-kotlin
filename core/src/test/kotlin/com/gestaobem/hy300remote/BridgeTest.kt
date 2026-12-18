package com.gestaobem.hy300remote

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BridgeTest {
  private val faker = seededFaker()

  private class FakeTransport : BridgeTransport {
    val calls = mutableListOf<Pair<String, String>>()
    val replies = ArrayDeque<HttpReply>()

    override fun post(
      url: String,
      body: String,
    ): HttpReply {
      calls += url to body
      if (replies.isEmpty()) error("sem resposta fake para $url")
      return replies.removeFirst()
    }

    fun reply(
      body: String,
      status: Int = 200,
    ) {
      replies += HttpReply(status, body)
    }
  }

  private fun clientWith(transport: FakeTransport) =
    BridgeClient("http://10.0.2.2:${faker.random.nextInt(1000..9999)}", transport)

  @Test
  fun invokeUrlDropsTrailingSlashAndEncodesCommand() {
    assertEquals("http://127.0.0.1:18770/invoke/get_host", invokeUrl("http://127.0.0.1:18770/", "get_host"))
    assertEquals("http://127.0.0.1:18770/invoke/send+key", invokeUrl("http://127.0.0.1:18770", "send key"))
  }

  @Test
  fun bodyEncoderBuildsJsonObjects() {
    assertEquals("{}", encodeBridgeBody())
    val code = faker.random.nextInt(1..255)
    val parsed = JSONObject(encodeBridgeBody(mapOf("code" to code, "flag" to true)))
    assertEquals(code, parsed.getInt("code"))
    assertTrue(parsed.getBoolean("flag"))
  }

  @Test
  fun responseDecodersAcceptValidPayloads() {
    val host = "${faker.internet.iPv4Address()}:${faker.random.nextInt(1000..60000)}"
    assertEquals(host, parseHostResponse("{\"host\":\"$host\"}"))
    val n = faker.random.nextInt(0..100)
    assertEquals(n, parseIntResponse("$n\n"))
    assertEquals(true, parseBooleanResponse("true"))
    assertEquals(false, parseBooleanResponse("false "))
    assertEquals("off", parseStringResponse("\"off\""))
    val dataUrl = PNG_DATA_PREFIX + faker.randomAlpha()
    val frame = parsePreviewFrameResponse("{\"dataUrl\":\"$dataUrl\",\"width\":1280,\"height\":720,\"power\":\"on\"}")
    assertEquals(PreviewFrame(dataUrl, 1280, 720, "on"), frame)
  }

  @Test
  fun responseDecodersRejectBadPayloadsCitingInput() {
    val junk = faker.randomAlpha()
    val hostErr = assertThrows { parseHostResponse("{\"host\":\"\"}") }
    assertTrue(hostErr.message!!.contains("host"))
    val intErr = assertThrows { parseIntResponse(junk) }
    assertTrue(intErr.message!!.contains(junk))
    val boolErr = assertThrows { parseBooleanResponse(junk) }
    assertTrue(boolErr.message!!.contains(junk))
    val stringErr = assertThrows { parseStringResponse("123") }
    assertTrue(stringErr.message!!.contains("123"))
    val frameErr = assertThrows { parsePreviewFrameResponse("{\"dataUrl\":\"x\"}") }
    assertTrue(frameErr.message!!.contains("width"))
    val badPower =
      assertThrows {
        parsePreviewFrameResponse(
          "{\"dataUrl\":\"x\",\"width\":1280,\"height\":720,\"power\":\"${faker.randomAlpha()}\"}",
        )
      }
    assertTrue(badPower.message!!.contains("power"))
    val notJson = assertThrows { parsePreviewFrameResponse(junk) }
    assertTrue(notJson.message!!.contains(junk))
  }

  @Test
  fun clientSendsExpectedCommandsAndArgs() {
    val transport = FakeTransport()
    val client = clientWith(transport)
    val host = "192.168.15.${faker.random.nextInt(2..250)}:3268"
    transport.reply("{\"host\":\"$host\"}")
    assertEquals(host, client.getHost())
    assertEquals("{}", transport.calls.last().second)
    assertTrue(
      transport.calls
        .last()
        .first
        .endsWith("/invoke/get_host"),
    )

    transport.reply("{\"host\":\"$host\"}")
    assertEquals(host, client.setHost(host))
    assertEquals(host, JSONObject(transport.calls.last().second).getString("host"))

    transport.reply("null")
    client.connectHost()
    assertTrue(
      transport.calls
        .last()
        .first
        .endsWith("/invoke/connect_host"),
    )
    assertEquals("{}", transport.calls.last().second)

    transport.reply("null")
    client.sendKey(23)
    assertEquals(23, JSONObject(transport.calls.last().second).getInt("code"))

    transport.reply("null")
    client.sendHome()
    assertTrue(
      transport.calls
        .last()
        .first
        .endsWith("/invoke/send_home"),
    )

    transport.reply("null")
    client.sendVolume("lower")
    assertEquals("lower", JSONObject(transport.calls.last().second).getString("adj"))

    val volume = faker.random.nextInt(0..15)
    transport.reply("$volume")
    assertEquals(volume, client.getVolume())
    transport.reply("$volume")
    assertEquals(volume, client.setVolume(volume))
    assertEquals(volume, JSONObject(transport.calls.last().second).getInt("index"))
    transport.reply("15")
    assertEquals(15, client.setVolume(999))

    transport.reply("null")
    client.sendTap(640, 360)
    val tap = JSONObject(transport.calls.last().second)
    assertEquals(640, tap.getInt("x"))
    assertEquals(360, tap.getInt("y"))

    transport.reply("null")
    client.sendSwipe(640, 360, 640, 240, 200)
    val swipe = JSONObject(transport.calls.last().second)
    assertEquals(240, swipe.getInt("y2"))
    assertEquals(200, swipe.getInt("durationMs"))

    transport.reply("null")
    client.sendMouse(MouseAction.DOWN, 12, 34)
    val mouse = JSONObject(transport.calls.last().second)
    assertEquals("DOWN", mouse.getString("action"))
    assertEquals(12, mouse.getInt("x"))

    val bright = faker.random.nextInt(0..100)
    transport.reply("$bright")
    assertEquals(bright, client.getBrightness())
    transport.reply("$bright")
    assertEquals(bright, client.nudgeBrightness(5))
    assertEquals(5, JSONObject(transport.calls.last().second).getInt("delta"))

    transport.reply("true")
    assertTrue(client.setLamp(true))
    assertEquals(true, JSONObject(transport.calls.last().second).getBoolean("on"))

    transport.reply("\"off\"")
    assertEquals("off", client.togglePower())

    transport.reply("\"on\"")
    assertEquals("on", client.getPower())
    assertTrue(
      transport.calls
        .last()
        .first
        .endsWith("/invoke/get_power"),
    )
    transport.reply("\"${faker.randomAlpha()}\"")
    val badPowerRead = assertThrows { client.getPower() }
    assertTrue(badPowerRead.message!!.contains("get_power"))
    assertTrue(badPowerRead.message!!.contains("power"))

    val dataUrl = PNG_DATA_PREFIX + faker.randomAlpha()
    transport.reply("{\"dataUrl\":\"$dataUrl\",\"width\":1280,\"height\":720,\"power\":\"on\"}")
    assertEquals(PreviewFrame(dataUrl, 1280, 720, "on"), client.previewFrame())
    assertTrue(
      transport.calls
        .last()
        .first
        .endsWith("/invoke/preview_frame"),
    )
  }

  @Test
  fun discoverHostUsesBridgeCommandAndSurfacesErrors() {
    val transport = FakeTransport()
    val client = clientWith(transport)
    val host = "192.168.15.${faker.random.nextInt(2..250)}:3268"
    transport.reply("{\"host\":\"$host\"}")
    assertEquals(host, client.discoverHost())
    assertEquals("{}", transport.calls.last().second)
    assertTrue(
      transport.calls
        .last()
        .first
        .endsWith("/invoke/discover_host"),
    )
    transport.reply("nenhum HY300 (rk3326_sgo) encontrado", status = 500)
    val notFound = assertThrows { client.discoverHost() }
    assertTrue(notFound.message!!.contains("discover_host"))
    assertTrue(notFound.message!!.contains("rk3326_sgo"))
    transport.reply("{\"host\":\"\"}")
    val malformed = assertThrows { client.discoverHost() }
    assertTrue(malformed.message!!.contains("discover_host"))
  }

  @Test
  fun clientRejectsInvalidInputBeforeTransport() {
    val transport = FakeTransport()
    val client = clientWith(transport)
    val junk = faker.randomAlpha()
    val volumeErr = assertThrows { client.sendVolume(junk) }
    assertTrue(volumeErr.message!!.contains(junk))
    assertTrue(transport.calls.isEmpty())
  }

  @Test
  fun clientSurfacesHttpAndTransportErrors() {
    val transport = FakeTransport()
    val client = clientWith(transport)
    transport.reply("boom ${faker.randomAlpha()}", status = 500)
    val httpErr = assertThrows { client.getHost() }
    assertTrue(httpErr.message!!.contains("500"))
    assertTrue(httpErr.message!!.contains("get_host"))
    assertTrue(httpErr.message!!.contains("boom"))

    val badJson =
      assertThrows {
        transport.reply(faker.randomAlpha())
        client.previewFrame()
      }
    assertTrue(badJson.message!!.contains("preview_frame"))

    val badPower =
      assertThrows {
        transport.reply("\"maybe\"")
        client.togglePower()
      }
    assertTrue(badPower.message!!.contains("maybe"))

    val broken =
      object : BridgeTransport {
        override fun post(
          url: String,
          body: String,
        ): HttpReply = throw IllegalStateException("recusou conexão")
      }
    val wrapped = assertThrows { BridgeClient("http://x", broken).connectHost() }
    assertTrue(wrapped.message!!.contains("connect_host"))
    assertTrue(wrapped.message!!.contains("recusou conexão"))
  }

  private fun assertThrows(block: () -> Unit): RuntimeException {
    try {
      block()
    } catch (err: RuntimeException) {
      return err
    }
    error("esperado exceção")
  }

  @Test
  fun bridgeErrorIsRuntimeException() {
    assertTrue(BridgeError("x") is RuntimeException)
    assertEquals("x", bridgeErrorText(BridgeError("x")))
    val plain = faker.randomAlpha()
    assertEquals(plain, bridgeErrorText(IllegalStateException(plain)))
    assertEquals("IllegalStateException", bridgeErrorText(IllegalStateException()))
  }
}
