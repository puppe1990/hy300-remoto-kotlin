package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream

class AudioStreamTest {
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
  fun audioConstantsMatchBridgeEndpoint() {
    assertEquals("/stream/audio", AUDIO_PATH)
    assertEquals("audio/L16", AUDIO_HTTP_MIME)
    assertEquals(48_000, AUDIO_RATE)
    assertEquals(2, AUDIO_CHANNELS)
    assertEquals("s16le", AUDIO_ENCODING)
    assertEquals("http://127.0.0.1:18770/stream/audio", audioStreamUrl())
    assertEquals("http://10.0.0.2:9000/stream/audio", audioStreamUrl("http://10.0.0.2:9000/"))
  }

  @Test
  fun clientOpensAudioStreamAndReturnsBody() {
    val transport = FakeStreamTransport()
    val pcm = ByteArray(faker.random.nextInt(16..64)) { faker.random.nextInt(0..255).toByte() }
    transport.responder = {
      StreamReply(200, "audio/L16; rate=48000; channels=2", 0, 0, ByteArrayInputStream(pcm))
    }
    val client = AudioStreamClient("http://127.0.0.1:18770", transport)
    val reply = client.open()
    assertEquals(listOf("http://127.0.0.1:18770/stream/audio"), transport.urls)
    assertEquals(200, reply.status)
    assertEquals("audio/L16; rate=48000; channels=2", reply.contentType)
    assertTrue(pcm.contentEquals(reply.body.readBytes()))
  }

  @Test
  fun clientAcceptsContentTypeParametersCaseInsensitive() {
    val transport = FakeStreamTransport()
    transport.responder = {
      StreamReply(200, "audio/l16; rate=48000; channels=2", 0, 0, ByteArrayInputStream(ByteArray(0)))
    }
    val reply = AudioStreamClient("http://127.0.0.1:18770", transport).open()
    assertEquals("audio/l16; rate=48000; channels=2", reply.contentType)
  }

  @Test
  fun clientRejectsHttpErrorsWithBodyAndClosesStream() {
    val transport = FakeStreamTransport()
    val detail = "método POST não é GET em /stream/audio"
    val body = CloseTrackingInputStream(detail.toByteArray(Charsets.UTF_8))
    transport.responder = { StreamReply(405, "text/plain", 0, 0, body) }
    val err = assertThrows { AudioStreamClient("http://127.0.0.1:18770", transport).open() }
    assertTrue(err.message!!.contains("áudio"))
    assertTrue(err.message!!.contains("405"))
    assertTrue(err.message!!.contains(detail))
    assertTrue(body.closed)
  }

  @Test
  fun clientRejectsWrongContentTypeCitingValueAndExpected() {
    val transport = FakeStreamTransport()
    val mime = "audio/${faker.randomAlpha()}"
    transport.responder = { StreamReply(200, mime, 0, 0, ByteArrayInputStream(ByteArray(0))) }
    val err = assertThrows { AudioStreamClient("http://127.0.0.1:18770", transport).open() }
    assertTrue(err.message!!.contains(mime))
    assertTrue(err.message!!.contains(AUDIO_HTTP_MIME))
    transport.responder = { StreamReply(200, null, 0, 0, ByteArrayInputStream(ByteArray(0))) }
    val missing = assertThrows { AudioStreamClient("http://127.0.0.1:18770", transport).open() }
    assertTrue(missing.message!!.contains("ausente"))
  }

  @Test
  fun clientWrapsTransportFailureKeepingCause() {
    val transport = FakeStreamTransport()
    val cause = IllegalStateException("recusou áudio ${faker.randomAlpha()}")
    transport.responder = { throw cause }
    val err = assertThrows { AudioStreamClient("http://127.0.0.1:18770", transport).open() }
    assertTrue(err.message!!.contains("áudio"))
    assertTrue(err.message!!.contains(cause.message!!))
    assertEquals(cause, err.cause)
  }

  @Test
  fun audioStreamErrorIsRuntimeException() {
    assertTrue(StreamError("x") is RuntimeException)
    val body: InputStream = ByteArrayInputStream(ByteArray(0))
    assertTrue(body.available() == 0)
  }
}
