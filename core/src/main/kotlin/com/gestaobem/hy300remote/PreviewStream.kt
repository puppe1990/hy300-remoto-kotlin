package com.gestaobem.hy300remote

import org.json.JSONObject
import java.io.InputStream

const val STREAM_PATH = "/stream/preview"
const val STREAM_HTTP_MIME = "video/h264"
const val STREAM_AVC_MIME = "video/avc"
const val STREAM_DEFAULT_WIDTH = 640
const val STREAM_DEFAULT_HEIGHT = 360
const val STREAM_RETRY_MS = 5_000L
const val POWER_POLL_MS = 1_000L

data class StreamReply(
  val status: Int,
  val contentType: String?,
  val width: Int,
  val height: Int,
  val body: InputStream,
)

interface StreamTransport {
  fun open(url: String): StreamReply
}

class StreamError(
  message: String,
  cause: Throwable? = null,
) : RuntimeException(message, cause)

fun streamUrl(baseUrl: String = BRIDGE_LOOPBACK_URL): String = "${baseUrl.trimEnd('/')}$STREAM_PATH"

fun streamDimension(
  raw: String?,
  fallback: Int,
): Int = raw?.trim()?.toIntOrNull()?.takeIf { it > 0 } ?: fallback

class PreviewStreamClient(
  private val baseUrl: String = BRIDGE_LOOPBACK_URL,
  private val transport: StreamTransport,
) {
  fun open(): StreamReply {
    val reply =
      try {
        transport.open(streamUrl(baseUrl))
      } catch (err: Exception) {
        throw StreamError("stream: ${err.message ?: err.javaClass.simpleName}", err)
      }
    if (reply.status != 200) {
      val detail =
        runCatching { reply.body.bufferedReader(Charsets.UTF_8).use { it.readText() } }
          .getOrNull()
          ?.trim()
          .orEmpty()
      runCatching { reply.body.close() }
      throw StreamError("stream: HTTP ${reply.status}: ${detail.ifEmpty { "sem corpo" }}")
    }
    val mime =
      reply.contentType
        ?.substringBefore(';')
        ?.trim()
        ?.lowercase()
    if (mime != STREAM_HTTP_MIME) {
      runCatching { reply.body.close() }
      throw StreamError(
        "stream: content-type ${JSONObject.quote(reply.contentType ?: "ausente")} não é $STREAM_HTTP_MIME",
      )
    }
    return reply
  }
}
