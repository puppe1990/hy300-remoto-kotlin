package com.gestaobem.hy300remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HostTest {
  private val faker = seededFaker()

  @Test
  fun defaultIsTheHy300OnThisLan() {
    assertEquals("192.168.15.4:3268", DEFAULT_HOST)
  }

  @Test
  fun acceptsIpv4AndHostnameWithPort() {
    val port = faker.random.nextInt(1024..40000)
    assertEquals(HostParse.Valid("10.0.0.9:$port"), parseHost("  10.0.0.9:$port "))
    assertEquals(HostParse.Valid("BZ-CCF3059164E0.local:3268"), parseHost("BZ-CCF3059164E0.local:3268"))
  }

  @Test
  fun rejectsEmptyAndMissingPortCitingValue() {
    val empty = parseHost("") as HostParse.Invalid
    assertTrue(empty.error.contains("vazio"))
    assertTrue(empty.error.contains("host:porta"))

    val missing = "sem-porta-${faker.randomAlpha()}"
    val noPort = parseHost(missing) as HostParse.Invalid
    assertTrue(noPort.error.contains(missing))
    assertTrue(noPort.error.contains("sem porta"))

    val nullResult = parseHost(null) as HostParse.Invalid
    assertTrue(nullResult.error.contains("vazio"))
  }

  @Test
  fun rejectsNonNumericAndOutOfRangePort() {
    val portText = faker.randomAlpha()
    val nonNumber = parseHost("192.168.15.4:$portText") as HostParse.Invalid
    assertTrue(nonNumber.error.contains(portText))
    assertTrue(nonNumber.error.contains("não é número"))

    val zero = parseHost("192.168.15.4:0") as HostParse.Invalid
    assertTrue(zero.error.contains("1–65535"))

    val hugePort = faker.random.nextInt(65536..99999)
    val huge = parseHost("192.168.15.4:$hugePort") as HostParse.Invalid
    assertTrue(huge.error.contains(hugePort.toString()))
    assertTrue(huge.error.contains("1–65535"))
  }

  @Test
  fun rejectsInvalidHostCharacters() {
    val raw = "bad host:3268"
    val invalid = parseHost(raw) as HostParse.Invalid
    assertTrue(invalid.error.contains(raw))
    assertTrue(invalid.error.contains("caractere inválido"))
  }
}
