package com.gestaobem.hy300remote

import org.json.JSONObject

const val DEFAULT_HOST = "192.168.15.4:3268"

sealed class HostParse {
  data class Valid(
    val host: String,
  ) : HostParse()

  data class Invalid(
    val error: String,
  ) : HostParse()
}

private val HOST_NAME_PATTERN = Regex("^[A-Za-z0-9._-]+$")

fun parseHost(raw: String?): HostParse {
  val text = raw ?: ""
  val trimmed = text.trim()
  if (trimmed.isEmpty()) {
    return HostParse.Invalid("host vazio ${quote(text)}, esperado host:porta (ex. $DEFAULT_HOST)")
  }
  val colon = trimmed.lastIndexOf(':')
  if (colon <= 0) {
    return HostParse.Invalid("host ${quote(trimmed)} sem porta, esperado host:porta (ex. $DEFAULT_HOST)")
  }
  val name = trimmed.substring(0, colon)
  val portText = trimmed.substring(colon + 1)
  if (portText.isEmpty() || portText.any { !it.isDigit() }) {
    return HostParse.Invalid("porta ${quote(portText)} em ${quote(trimmed)} não é número, esperado 1–65535")
  }
  val port = portText.toIntOrNull()
  if (port == null || port < 1 || port > 65535) {
    return HostParse.Invalid("porta $portText em ${quote(trimmed)} fora de 1–65535")
  }
  if (!HOST_NAME_PATTERN.matches(name)) {
    return HostParse.Invalid("host ${quote(trimmed)} tem caractere inválido, esperado hostname ou IPv4")
  }
  return HostParse.Valid("$name:$port")
}

private fun quote(value: String): String = JSONObject.quote(value)
