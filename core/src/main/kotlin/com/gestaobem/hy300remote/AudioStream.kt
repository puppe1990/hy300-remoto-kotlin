package com.gestaobem.hy300remote

const val AUDIO_PATH = "/stream/audio"
const val AUDIO_HTTP_MIME = "audio/L16"
const val AUDIO_RATE = 48_000
const val AUDIO_CHANNELS = 2
const val AUDIO_ENCODING = "s16le"

fun audioStreamUrl(baseUrl: String = BRIDGE_LOOPBACK_URL): String = "${baseUrl.trimEnd('/')}$AUDIO_PATH"

class AudioStreamClient(
  private val baseUrl: String = BRIDGE_LOOPBACK_URL,
  private val transport: StreamTransport,
) {
  fun open(): StreamReply = openStreamReply(transport, audioStreamUrl(baseUrl), AUDIO_HTTP_MIME, "áudio")
}
