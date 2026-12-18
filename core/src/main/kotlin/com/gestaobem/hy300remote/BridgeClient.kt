package com.gestaobem.hy300remote

import org.json.JSONObject

data class HttpReply(
  val status: Int,
  val body: String,
)

interface BridgeTransport {
  fun post(
    url: String,
    body: String,
  ): HttpReply
}

class BridgeError(
  message: String,
  cause: Throwable? = null,
) : RuntimeException(message, cause)

fun bridgeErrorText(err: Exception): String = (err as? BridgeError)?.message ?: err.message ?: err.javaClass.simpleName

class BridgeClient(
  private val baseUrl: String,
  private val transport: BridgeTransport,
) {
  fun getHost(): String = decode("get_host", null, ::parseHostResponse)

  fun discoverHost(): String = decode("discover_host", null, ::parseHostResponse)

  fun setHost(host: String): String = decode("set_host", mapOf("host" to host), ::parseHostResponse)

  fun connectHost() {
    invoke("connect_host")
  }

  fun sendKey(code: Int) {
    invoke("send_key", mapOf("code" to code))
  }

  fun sendHome() {
    invoke("send_home")
  }

  fun sendVolume(adj: String) {
    val parsed = parseVolumeAdj(adj)
    if (parsed == null) {
      throw BridgeError("ajuste de volume ${JSONObject.quote(adj)} não é raise|lower|same")
    }
    invoke("send_volume", mapOf("adj" to parsed))
  }

  fun getVolume(): Int = decode("get_volume", null, ::parseIntResponse)

  fun setVolume(index: Int): Int = decode("set_volume", mapOf("index" to clampVolume(index)), ::parseIntResponse)

  fun sendTap(
    x: Int,
    y: Int,
  ) {
    invoke("send_tap", mapOf("x" to x, "y" to y))
  }

  fun sendSwipe(
    x1: Int,
    y1: Int,
    x2: Int,
    y2: Int,
    durationMs: Int,
  ) {
    invoke(
      "send_swipe",
      mapOf("x1" to x1, "y1" to y1, "x2" to x2, "y2" to y2, "durationMs" to durationMs),
    )
  }

  fun sendMouse(
    action: MouseAction,
    x: Int,
    y: Int,
  ) {
    invoke("send_mouse", mapOf("action" to action.name, "x" to x, "y" to y))
  }

  fun getBrightness(): Int = decode("get_brightness", null, ::parseIntResponse)

  fun nudgeBrightness(delta: Int): Int = decode("nudge_brightness", mapOf("delta" to delta), ::parseIntResponse)

  fun setLamp(on: Boolean): Boolean = decode("set_lamp", mapOf("on" to on), ::parseBooleanResponse)

  fun togglePower(): String = decode("toggle_power", null, ::parsePowerResponse)

  fun getPower(): String = decode("get_power", null, ::parsePowerResponse)

  fun previewFrame(): PreviewFrame = decode("preview_frame", null, ::parsePreviewFrameResponse)

  private fun invoke(
    command: String,
    args: Map<String, Any>? = null,
  ): String {
    val url = invokeUrl(baseUrl, command)
    val body = encodeBridgeBody(args)
    val reply =
      try {
        transport.post(url, body)
      } catch (err: Exception) {
        throw BridgeError("$command: ${err.message ?: err.javaClass.simpleName}", err)
      }
    if (reply.status != 200) {
      throw BridgeError("$command: HTTP ${reply.status}: ${reply.body.trim()}")
    }
    return reply.body
  }

  private fun <T> decode(
    command: String,
    args: Map<String, Any>?,
    decoder: (String) -> T,
  ): T {
    val body = invoke(command, args)
    return try {
      decoder(body)
    } catch (err: IllegalArgumentException) {
      throw BridgeError("$command: ${err.message}", err)
    }
  }
}
