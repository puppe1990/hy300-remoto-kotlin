package com.gestaobem.hy300remote

private const val INITIAL_BUFFER_BYTES = 8_192
private const val START_CODE_PREFIX_KEEP = 3

/**
 * Fatiador de fluxo H.264 Annex B (saída de `screenrecord --output-format=h264`):
 * aceita chunks de qualquer tamanho e devolve NALs completos, cada um com seu start code.
 */
class H264NalSplitter {
  private var data = ByteArray(INITIAL_BUFFER_BYTES)
  private var size = 0

  fun feed(chunk: ByteArray): List<ByteArray> = feed(chunk, 0, chunk.size)

  fun feed(
    chunk: ByteArray,
    offset: Int,
    length: Int,
  ): List<ByteArray> {
    if (length <= 0) return emptyList()
    append(chunk, offset, length)
    return drainCompleted()
  }

  fun finish(): List<ByteArray> {
    if (!startsWithStartCode()) {
      size = 0
      return emptyList()
    }
    val last = data.copyOf(size)
    size = 0
    return listOf(last)
  }

  private fun append(
    chunk: ByteArray,
    offset: Int,
    length: Int,
  ) {
    ensureCapacity(size + length)
    System.arraycopy(chunk, offset, data, size, length)
    size += length
  }

  private fun ensureCapacity(required: Int) {
    if (required <= data.size) return
    var next = data.size
    while (next < required) next *= 2
    data = data.copyOf(next)
  }

  private fun drainCompleted(): List<ByteArray> {
    val emitted = mutableListOf<ByteArray>()
    if (!alignFirstStartCode()) return emitted
    while (true) {
      val codeLength = startCodeLengthAtZero()
      val next = findStartCode(codeLength, codeLength) ?: break
      emitted += data.copyOfRange(0, next)
      shiftLeft(next)
    }
    return emitted
  }

  private fun alignFirstStartCode(): Boolean {
    val start = findStartCode(0, 0)
    if (start == null) {
      if (size > START_CODE_PREFIX_KEEP) shiftLeft(size - START_CODE_PREFIX_KEEP)
      return false
    }
    if (start > 0) shiftLeft(start)
    return true
  }

  private fun findStartCode(
    from: Int,
    leadingZeroFloor: Int,
  ): Int? {
    var i = from
    while (i + 2 < size) {
      if (data[i].toInt() == 0 && data[i + 1].toInt() == 0 && data[i + 2].toInt() == 1) {
        return if (i > leadingZeroFloor && data[i - 1].toInt() == 0) i - 1 else i
      }
      i++
    }
    return null
  }

  private fun startCodeLengthAtZero(): Int =
    if (size >= 4 && data[0].toInt() == 0 && data[1].toInt() == 0 && data[2].toInt() == 0 && data[3].toInt() == 1) {
      4
    } else {
      3
    }

  private fun startsWithStartCode(): Boolean {
    if (size >= 4 && data[0].toInt() == 0 && data[1].toInt() == 0 && data[2].toInt() == 0 && data[3].toInt() == 1) {
      return true
    }
    return size >= 3 && data[0].toInt() == 0 && data[1].toInt() == 0 && data[2].toInt() == 1
  }

  private fun shiftLeft(count: Int) {
    val remaining = size - count
    if (remaining > 0) System.arraycopy(data, count, data, 0, remaining)
    size = remaining
  }
}
