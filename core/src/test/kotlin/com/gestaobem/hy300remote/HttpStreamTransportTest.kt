package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class HttpStreamTransportTest {
  private val faker = seededFaker()

  private class StreamServer(
    private val status: Int,
    private val headers: String,
    private val body: ByteArray,
  ) {
    private val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
    val port: Int = server.localPort
    private val done = CountDownLatch(1)

    @Volatile var requestLine: String = ""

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
      while (true) {
        val line = input.readLine() ?: break
        if (line.isEmpty()) break
      }
      val out = socket.getOutputStream()
      val reason = if (status == 200) "OK" else "ERR"
      out.write("HTTP/1.1 $status $reason\r\n".toByteArray(Charsets.UTF_8))
      out.write(headers.toByteArray(Charsets.UTF_8))
      out.write("Connection: close\r\n\r\n".toByteArray(Charsets.UTF_8))
      out.write(body)
      out.flush()
    }

    fun await() {
      assertTrue("servidor fake travou", done.await(5, TimeUnit.SECONDS))
    }
  }

  @Test
  fun opensGetStreamAndParsesDimensionsFromHeaders() {
    val width = faker.random.nextInt(320..1280)
    val height = faker.random.nextInt(180..720)
    val body = ByteArray(faker.random.nextInt(16..64)) { faker.random.nextInt(1..125).toByte() }
    val server =
      StreamServer(
        200,
        "Content-Type: video/h264\r\nx-frame-width: $width\r\nx-frame-height: $height\r\n",
        body,
      )
    server.start()
    val reply =
      HttpStreamTransport(connectTimeoutMs = 2000, readTimeoutMs = 3000).open(
        "http://127.0.0.1:${server.port}/stream/preview",
      )
    val got = reply.body.use { it.readBytes() }
    server.await()
    assertEquals("GET /stream/preview HTTP/1.1", server.requestLine)
    assertEquals(200, reply.status)
    assertEquals("video/h264", reply.contentType)
    assertEquals(width, reply.width)
    assertEquals(height, reply.height)
    assertTrue(body.contentEquals(got))
  }

  @Test
  fun missingDimensionHeadersUseStreamDefaults() {
    val server = StreamServer(200, "Content-Type: video/h264\r\n", byteArrayOf(1, 2, 3))
    server.start()
    val reply =
      HttpStreamTransport(connectTimeoutMs = 2000, readTimeoutMs = 3000).open(
        "http://127.0.0.1:${server.port}/stream/preview",
      )
    reply.body.use { it.readBytes() }
    server.await()
    assertEquals(STREAM_DEFAULT_WIDTH, reply.width)
    assertEquals(STREAM_DEFAULT_HEIGHT, reply.height)
  }

  @Test
  fun returnsErrorStatusAndBodyText() {
    val detail = "método POST não é GET ${faker.randomAlpha()}"
    val server =
      StreamServer(
        405,
        "Content-Type: text/plain; charset=utf-8\r\n",
        detail.toByteArray(Charsets.UTF_8),
      )
    server.start()
    val reply =
      HttpStreamTransport(connectTimeoutMs = 2000, readTimeoutMs = 3000).open(
        "http://127.0.0.1:${server.port}/stream/preview",
      )
    val text = reply.body.use { it.readBytes().toString(Charsets.UTF_8) }
    server.await()
    assertEquals(405, reply.status)
    assertEquals("text/plain", reply.contentType)
    assertEquals(detail, text)
  }
}
