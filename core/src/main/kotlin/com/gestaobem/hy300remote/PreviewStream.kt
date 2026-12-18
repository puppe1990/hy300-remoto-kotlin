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
  fun open(): StreamReply = openStreamReply(transport, streamUrl(baseUrl), STREAM_HTTP_MIME, "stream")
}

internal fun openStreamReply(
  transport: StreamTransport,
  url: String,
  expectedMime: String,
  label: String,
): StreamReply {
  val reply =
    try {
      transport.open(url)
    } catch (err: Exception) {
      throw StreamError("$label: ${err.message ?: err.javaClass.simpleName}", err)
    }
  if (reply.status != 200) throw streamHttpError(label, reply)
  if (mediaType(reply.contentType) != expectedMime.lowercase()) {
    throw streamMimeError(label, reply, expectedMime)
  }
  return reply
}

private fun readErrorDetail(body: InputStream): String =
  runCatching { body.bufferedReader(Charsets.UTF_8).use { it.readText() } }
    .getOrNull()
    ?.trim()
    .orEmpty()

private fun mediaType(contentType: String?): String? = contentType?.substringBefore(';')?.trim()?.lowercase()

private fun streamHttpError(
  label: String,
  reply: StreamReply,
): StreamError {
  val detail = readErrorDetail(reply.body)
  return StreamError("$label: HTTP ${reply.status}: ${detail.ifEmpty { "sem corpo" }}")
}

private fun streamMimeError(
  label: String,
  reply: StreamReply,
  expectedMime: String,
): StreamError {
  runCatching { reply.body.close() }
  return StreamError(
    "$label: content-type ${JSONObject.quote(reply.contentType ?: "ausente")} não é $expectedMime",
  )
}
