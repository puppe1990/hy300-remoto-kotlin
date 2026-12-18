package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream

class PreviewStreamTest {
  private val faker = seededFaker()

  private class CloseTrackingInputStream(
    bytes: ByteArray,
  ) : ByteArrayInputStream(bytes) {
    var closed = false

    override fun close() {
      closed = true
      super.close()
    }
  }

  private class FakeStreamTransport : StreamTransport {
    val urls = mutableListOf<String>()
    var responder: (String) -> StreamReply = { error("sem reply fake para $it") }

    override fun open(url: String): StreamReply {
      urls += url
      return responder(url)
    }
  }

  private fun assertThrows(block: () -> Unit): StreamError {
    try {
      block()
    } catch (err: StreamError) {
      return err
    }
    error("esperado StreamError")
  }

  @Test
  fun streamConstantsMatchBridgeEndpoint() {
    assertEquals("/stream/preview", STREAM_PATH)
    assertEquals("video/h264", STREAM_HTTP_MIME)
    assertEquals("video/avc", STREAM_AVC_MIME)
    assertEquals(640, STREAM_DEFAULT_WIDTH)
    assertEquals(360, STREAM_DEFAULT_HEIGHT)
    assertEquals(5_000L, STREAM_RETRY_MS)
    assertEquals(1_000L, POWER_POLL_MS)
    assertEquals("http://127.0.0.1:18770/stream/preview", streamUrl())
    assertEquals("http://10.0.0.2:9000/stream/preview", streamUrl("http://10.0.0.2:9000/"))
  }

  @Test
  fun streamDimensionFallsBackWhenMissingOrInvalid() {
    val width = faker.random.nextInt(320..1920)
    assertEquals(width, streamDimension("$width", 640))
    assertEquals(width, streamDimension(" $width ", 640))
    assertEquals(640, streamDimension(null, 640))
    assertEquals(360, streamDimension(faker.randomAlpha(), 360))
    assertEquals(360, streamDimension("0", 360))
    assertEquals(360, streamDimension("-12", 360))
  }

  @Test
  fun clientOpensStreamAndReturnsBody() {
    val transport = FakeStreamTransport()
    val bytes = byteArrayOf(0, 0, 0, 1, 0x67, 0x42)
    val width = faker.random.nextInt(320..1280)
    val height = faker.random.nextInt(180..720)
    transport.responder = { StreamReply(200, STREAM_HTTP_MIME, width, height, ByteArrayInputStream(bytes)) }
    val client = PreviewStreamClient("http://127.0.0.1:18770", transport)
    val reply = client.open()
    assertEquals(listOf("http://127.0.0.1:18770/stream/preview"), transport.urls)
    assertEquals(200, reply.status)
    assertEquals(STREAM_HTTP_MIME, reply.contentType)
    assertEquals(width, reply.width)
    assertEquals(height, reply.height)
    assertTrue(bytes.contentEquals(reply.body.readBytes()))
  }

  @Test
  fun clientAcceptsContentTypeParameters() {
    val transport = FakeStreamTransport()
    transport.responder =
      { StreamReply(200, "video/h264; charset=binary", 640, 360, ByteArrayInputStream(ByteArray(0))) }
    val reply = PreviewStreamClient("http://127.0.0.1:18770", transport).open()
    assertEquals("video/h264; charset=binary", reply.contentType)
  }

  @Test
  fun clientRejectsHttpErrorsWithBodyAndClosesStream() {
    val transport = FakeStreamTransport()
    val detail = "método POST não é GET em /stream/preview"
    val body = CloseTrackingInputStream(detail.toByteArray(Charsets.UTF_8))
    transport.responder = { StreamReply(405, "text/plain", 640, 360, body) }
    val err = assertThrows { PreviewStreamClient("http://127.0.0.1:18770", transport).open() }
    assertTrue(err.message!!.contains("stream"))
    assertTrue(err.message!!.contains("405"))
    assertTrue(err.message!!.contains(detail))
    assertTrue(body.closed)
  }

  @Test
  fun clientRejectsWrongContentTypeCitingValueAndExpected() {
    val transport = FakeStreamTransport()
    val mime = "video/${faker.randomAlpha()}"
    transport.responder = { StreamReply(200, mime, 640, 360, ByteArrayInputStream(ByteArray(0))) }
    val err = assertThrows { PreviewStreamClient("http://127.0.0.1:18770", transport).open() }
    assertTrue(err.message!!.contains(mime))
    assertTrue(err.message!!.contains(STREAM_HTTP_MIME))
    transport.responder = { StreamReply(200, null, 640, 360, ByteArrayInputStream(ByteArray(0))) }
    val missing = assertThrows { PreviewStreamClient("http://127.0.0.1:18770", transport).open() }
    assertTrue(missing.message!!.contains("ausente"))
  }

  @Test
  fun clientWrapsTransportFailureKeepingCause() {
    val transport = FakeStreamTransport()
    val cause = IllegalStateException("recusou conexão ${faker.randomAlpha()}")
    transport.responder = { throw cause }
    val client = PreviewStreamClient("http://127.0.0.1:18770", transport)
    val err = assertThrows { client.open() }
    assertTrue(err.message!!.contains("stream"))
    assertTrue(err.message!!.contains(cause.message!!))
    assertEquals(cause, err.cause)
  }

  @Test
  fun streamErrorIsRuntimeException() {
    assertTrue(StreamError("x") is RuntimeException)
    val body: InputStream = ByteArrayInputStream(ByteArray(0))
    assertTrue(body.available() == 0)
  }
}
