package com.gestaobem.hy300remote

import java.io.ByteArrayInputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL

class HttpStreamTransport(
  private val connectTimeoutMs: Int = 3_000,
  private val readTimeoutMs: Int = 10_000,
) : StreamTransport {
  override fun open(url: String): StreamReply {
    val connection = URL(url).openConnection(Proxy.NO_PROXY) as HttpURLConnection
    connection.requestMethod = "GET"
    connection.connectTimeout = connectTimeoutMs
    connection.readTimeout = readTimeoutMs
    connection.useCaches = false
    connection.instanceFollowRedirects = false
    val status = connection.responseCode
    val raw = if (status in 200..299) connection.inputStream else connection.errorStream
    val body = raw ?: ByteArrayInputStream(ByteArray(0))
    val contentType = connection.contentType?.substringBefore(';')?.trim()
    val width = streamDimension(connection.getHeaderField("x-frame-width"), STREAM_DEFAULT_WIDTH)
    val height = streamDimension(connection.getHeaderField("x-frame-height"), STREAM_DEFAULT_HEIGHT)
    return StreamReply(status, contentType, width, height, AbortOnClose(body, connection))
  }
}

private class AbortOnClose(
  raw: InputStream,
  private val connection: HttpURLConnection,
) : FilterInputStream(raw) {
  override fun close() {
    try {
      super.close()
    } finally {
      connection.disconnect()
    }
  }
}
