package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class HttpTransportTest {
  private val faker = seededFaker()

  private class OneShotServer(
    private val status: Int,
    private val body: String,
  ) {
    private val server = ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))
    val port: Int = server.localPort
    private val done = CountDownLatch(1)

    @Volatile var requestLine: String = ""

    @Volatile var headers: String = ""

    @Volatile var bodyText: String = ""

    fun start() {
      Thread {
        try {
          server.accept().use { socket -> handle(socket) }
        } finally {
          server.close()
          done.countDown()
        }
      }.start()
    }

    private fun handle(socket: Socket) {
      val input = socket.getInputStream().bufferedReader(Charsets.UTF_8)
      requestLine = input.readLine() ?: ""
      val headerLines = mutableListOf<String>()
      var contentLength = 0
      while (true) {
        val line = input.readLine() ?: break
        if (line.isEmpty()) break
        headerLines += line
        if (line.lowercase().startsWith("content-length:")) {
          contentLength = line.substringAfter(':').trim().toIntOrNull() ?: 0
        }
      }
      headers = headerLines.joinToString("\n")
      val chars = CharArray(contentLength)
      var read = 0
      while (read < contentLength) {
        val got = input.read(chars, read, contentLength - read)
        if (got <= 0) break
        read += got
      }
      bodyText = String(chars, 0, read)
      val bytes = body.toByteArray(Charsets.UTF_8)
      val reason = if (status == 200) "OK" else "ERR"
      val out = socket.getOutputStream()
      out.write("HTTP/1.1 $status $reason\r\n".toByteArray(Charsets.UTF_8))
      out.write("Content-Type: application/json\r\n".toByteArray(Charsets.UTF_8))
      out.write("Content-Length: ${bytes.size}\r\n".toByteArray(Charsets.UTF_8))
      out.write("Connection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
      out.write(bytes)
      out.flush()
    }

    fun await() {
      assertTrue("servidor fake travou", done.await(5, TimeUnit.SECONDS))
    }
  }

  @Test
  fun postsJsonBodyAndReadsSuccessResponse() {
    val host = "${faker.internet.iPv4Address()}:${faker.random.nextInt(1000..60000)}"
    val payload = "{\"host\":\"$host\"}"
    val server = OneShotServer(200, payload)
    server.start()
    val transport = HttpBridgeTransport(connectTimeoutMs = 2000, readTimeoutMs = 3000)
    val reply = transport.post("http://127.0.0.1:${server.port}/invoke/get_host", "{}")
    server.await()
    assertEquals(200, reply.status)
    assertEquals(payload, reply.body)
    assertEquals("POST /invoke/get_host HTTP/1.1", server.requestLine)
    assertTrue(server.headers.contains("Content-Type: application/json", ignoreCase = true))
    assertEquals("{}", server.bodyText)
  }

  @Test
  fun readsErrorBodyOnNon2xxResponse() {
    val detail = "falha ${faker.randomAlpha()}"
    val server = OneShotServer(500, detail)
    server.start()
    val transport = HttpBridgeTransport(connectTimeoutMs = 2000, readTimeoutMs = 3000)
    val reply = transport.post("http://127.0.0.1:${server.port}/invoke/preview_frame", "{\"k\":1}")
    server.await()
    assertEquals(500, reply.status)
    assertEquals(detail, reply.body)
    assertEquals("{\"k\":1}", server.bodyText)
  }
}
