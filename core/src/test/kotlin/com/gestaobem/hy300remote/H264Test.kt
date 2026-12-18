package com.gestaobem.hy300remote

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class H264Test {
  private val faker = seededFaker()

  private fun startCode(fourByte: Boolean): ByteArray = if (fourByte) byteArrayOf(0, 0, 0, 1) else byteArrayOf(0, 0, 1)

  private fun fakeNal(
    type: Int,
    payloadSize: Int,
    fourByte: Boolean,
  ): ByteArray {
    val header = byteArrayOf((type and 0x1f).toByte())
    val payload = ByteArray(payloadSize) { faker.random.nextInt(1, 125).toByte() }
    return startCode(fourByte) + header + payload
  }

  @Test
  fun splitterEmitsNalsAcrossArbitraryChunkBoundaries() {
    val nals =
      listOf(
        fakeNal(7, 12, fourByte = true),
        fakeNal(8, 4, fourByte = true),
        fakeNal(5, 40, fourByte = false),
        fakeNal(1, 25, fourByte = true),
      )
    val stream = nals.reduce { acc, bytes -> acc + bytes }
    repeat(5) {
      val splitter = H264NalSplitter()
      val emitted = mutableListOf<ByteArray>()
      var cursor = 0
      while (cursor < stream.size) {
        val size = faker.random.nextInt(1, 9).coerceAtMost(stream.size - cursor)
        emitted += splitter.feed(stream.copyOfRange(cursor, cursor + size))
        cursor += size
      }
      emitted += splitter.finish()
      assertEquals(nals.size, emitted.size)
      for (i in nals.indices) assertArrayEquals(nals[i], emitted[i])
    }
  }

  @Test
  fun splitterDoesNotEmitPartialStartCode() {
    val splitter = H264NalSplitter()
    val nal = fakeNal(7, 6, fourByte = true)
    assertTrue(splitter.feed(nal.copyOfRange(0, 2)).isEmpty())
    assertTrue(splitter.feed(nal.copyOfRange(2, nal.size)).isEmpty())
    val finished = splitter.finish()
    assertEquals(1, finished.size)
    assertArrayEquals(nal, finished.first())
  }

  @Test
  fun splitterSkipsLeadingGarbageAndHandlesEmptyInput() {
    val splitter = H264NalSplitter()
    val nal = fakeNal(5, 10, fourByte = false)
    val garbage = byteArrayOf(9, 8, 7)
    assertTrue(splitter.feed(garbage).isEmpty())
    assertTrue(splitter.feed(nal).isEmpty())
    val finished = splitter.finish()
    assertEquals(1, finished.size)
    assertArrayEquals(nal, finished.first())
    assertTrue(H264NalSplitter().finish().isEmpty())
    assertFalse(H264NalSplitter().feed(ByteArray(0)).isNotEmpty())
  }
}
