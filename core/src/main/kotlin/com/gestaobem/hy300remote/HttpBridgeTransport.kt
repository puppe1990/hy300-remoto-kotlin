package com.gestaobem.hy300remote

import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL

class HttpBridgeTransport(
  private val connectTimeoutMs: Int = 3_000,
  private val readTimeoutMs: Int = 15_000,
) : BridgeTransport {
  override fun post(
    url: String,
    body: String,
  ): HttpReply {
    val connection = URL(url).openConnection(Proxy.NO_PROXY) as HttpURLConnection
    try {
      connection.requestMethod = "POST"
      connection.doOutput = true
      connection.connectTimeout = connectTimeoutMs
      connection.readTimeout = readTimeoutMs
      connection.useCaches = false
      connection.instanceFollowRedirects = false
      connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
      connection.outputStream.use { out -> out.write(body.toByteArray(Charsets.UTF_8)) }
      val status = connection.responseCode
      val stream = if (status in 200..299) connection.inputStream else connection.errorStream
      val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
      return HttpReply(status, text)
    } finally {
      connection.disconnect()
    }
  }
}
