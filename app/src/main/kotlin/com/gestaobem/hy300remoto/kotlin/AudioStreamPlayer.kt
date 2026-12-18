package com.gestaobem.hy300remoto.kotlin

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.gestaobem.hy300remote.AUDIO_RATE
import com.gestaobem.hy300remote.AudioStreamClient
import com.gestaobem.hy300remote.StreamError
import java.io.InputStream
import java.util.concurrent.atomic.AtomicBoolean

private const val AUDIO_CHUNK_BYTES = 4096
private const val AUDIO_TRACK_BUFFER_BYTES = 16 * 1024

class AudioStreamPlayer(
  private val client: AudioStreamClient,
  private val onFinished: (Exception?) -> Unit,
) {
  private val closed = AtomicBoolean(false)

  @Volatile private var body: InputStream? = null
  private val worker = Thread({ run() }, "hy300-audio-stream")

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
    var track: AudioTrack? = null
    try {
      val reply = client.open()
      body = reply.body
      if (closed.get()) return
      track = createAudioTrack()
      track.play()
      pump(track, reply.body)
      if (!closed.get()) failure = StreamError("áudio encerrado pelo bridge")
    } catch (err: Exception) {
      if (!closed.get()) failure = err
    } finally {
      val active = body
      body = null
      if (active != null) runCatching { active.close() }
      if (track != null) releaseAudioTrack(track)
      onFinished(failure)
    }
  }

  private fun pump(
    track: AudioTrack,
    input: InputStream,
  ) {
    val buffer = ByteArray(AUDIO_CHUNK_BYTES)
    while (!closed.get()) {
      val read = input.read(buffer)
      if (read < 0) break
      if (read == 0) continue
      writeAll(track, buffer, read)
    }
  }

  private fun writeAll(
    track: AudioTrack,
    buffer: ByteArray,
    length: Int,
  ) {
    var offset = 0
    while (offset < length && !closed.get()) {
      val written = track.write(buffer, offset, length - offset, AudioTrack.WRITE_BLOCKING)
      if (written < 0) throw StreamError("AudioTrack.write=$written")
      offset += written
    }
  }

  private fun createAudioTrack(): AudioTrack {
    val minBuffer =
      AudioTrack.getMinBufferSize(AUDIO_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
    val track =
      AudioTrack
        .Builder()
        .setAudioAttributes(mediaAudioAttributes())
        .setAudioFormat(stereoPcmFormat())
        .setBufferSizeInBytes(maxOf(minBuffer, AUDIO_TRACK_BUFFER_BYTES))
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()
    if (track.state == AudioTrack.STATE_INITIALIZED) return track
    val state = track.state
    track.release()
    throw StreamError("AudioTrack não inicializou (estado=$state, esperado ${AudioTrack.STATE_INITIALIZED})")
  }

  private fun releaseAudioTrack(track: AudioTrack) {
    runCatching { track.pause() }
    runCatching { track.flush() }
    runCatching { track.stop() }
    runCatching { track.release() }
  }
}

private fun mediaAudioAttributes(): AudioAttributes =
  AudioAttributes
    .Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA)
    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
    .build()

private fun stereoPcmFormat(): AudioFormat =
  AudioFormat
    .Builder()
    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
    .setSampleRate(AUDIO_RATE)
    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
    .build()
