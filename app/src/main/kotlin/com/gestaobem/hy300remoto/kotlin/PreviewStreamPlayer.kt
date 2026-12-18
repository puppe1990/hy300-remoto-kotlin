package com.gestaobem.hy300remoto.kotlin

import android.media.MediaCodec
import android.media.MediaFormat
import android.view.Surface
import com.gestaobem.hy300remote.H264NalSplitter
import com.gestaobem.hy300remote.PreviewStreamClient
import com.gestaobem.hy300remote.STREAM_AVC_MIME
import com.gestaobem.hy300remote.StreamError
import java.io.InputStream
import java.util.concurrent.atomic.AtomicBoolean

private const val READ_CHUNK_BYTES = 64 * 1024
private const val INPUT_TIMEOUT_US = 10_000L

class PreviewStreamPlayer(
  private val client: PreviewStreamClient,
  private val surface: Surface,
  private val onFirstFrame: () -> Unit,
  private val onFinished: (Exception?) -> Unit,
) {
  private val closed = AtomicBoolean(false)

  @Volatile private var body: InputStream? = null
  private val worker = Thread({ run() }, "hy300-preview-stream")

  fun start() {
    worker.start()
  }

  fun stop() {
    if (!closed.compareAndSet(false, true)) return
    runCatching { body?.close() }
    worker.interrupt()
  }

  private fun run() {
    var failure: Exception? = null
    var codec: MediaCodec? = null
    try {
      val reply = client.open()
      body = reply.body
      if (closed.get()) return
      codec = createDecoder(reply.width, reply.height)
      feed(codec, reply.body)
      if (!closed.get()) failure = StreamError("stream encerrado pelo bridge")
    } catch (err: Exception) {
      if (!closed.get()) failure = err
    } finally {
      val active = body
      body = null
      if (active != null) runCatching { active.close() }
      if (codec != null) releaseDecoder(codec)
      runCatching { surface.release() }
      onFinished(failure)
    }
  }

  private fun createDecoder(
    width: Int,
    height: Int,
  ): MediaCodec {
    val format = MediaFormat.createVideoFormat(STREAM_AVC_MIME, width, height)
    val codec = MediaCodec.createDecoderByType(STREAM_AVC_MIME)
    try {
      codec.configure(format, surface, null, 0)
      codec.start()
    } catch (err: Exception) {
      runCatching { codec.release() }
      throw err
    }
    return codec
  }

  private fun feed(
    codec: MediaCodec,
    input: InputStream,
  ) {
    val buffer = ByteArray(READ_CHUNK_BYTES)
    val info = MediaCodec.BufferInfo()
    val splitter = H264NalSplitter()
    var rendered = false
    while (!closed.get()) {
      rendered = drain(codec, info, rendered)
      val read = input.read(buffer)
      if (read < 0) break
      for (nal in splitter.feed(buffer, 0, read)) rendered = queueNal(codec, info, nal, rendered)
    }
    if (!closed.get()) {
      for (nal in splitter.finish()) rendered = queueNal(codec, info, nal, rendered)
      drain(codec, info, rendered)
    }
  }

  private fun drain(
    codec: MediaCodec,
    info: MediaCodec.BufferInfo,
    rendered: Boolean,
  ): Boolean {
    var got = rendered
    while (true) {
      val index = codec.dequeueOutputBuffer(info, 0)
      if (index >= 0) {
        codec.releaseOutputBuffer(index, true)
        if (!got) {
          got = true
          onFirstFrame()
        }
      } else if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
        continue
      } else {
        break
      }
    }
    return got
  }

  private fun queueNal(
    codec: MediaCodec,
    info: MediaCodec.BufferInfo,
    nal: ByteArray,
    rendered: Boolean,
  ): Boolean {
    var got = rendered
    var offset = 0
    while (offset < nal.size && !closed.get()) {
      got = drain(codec, info, got)
      val index = codec.dequeueInputBuffer(INPUT_TIMEOUT_US)
      if (index < 0) continue
      val buffer = codec.getInputBuffer(index) ?: continue
      val take = minOf(buffer.remaining(), nal.size - offset)
      if (take <= 0) return got
      buffer.put(nal, offset, take)
      codec.queueInputBuffer(index, 0, take, System.nanoTime() / 1000, 0)
      offset += take
    }
    return got
  }

  private fun releaseDecoder(codec: MediaCodec) {
    runCatching { codec.stop() }
    runCatching { codec.release() }
  }
}
