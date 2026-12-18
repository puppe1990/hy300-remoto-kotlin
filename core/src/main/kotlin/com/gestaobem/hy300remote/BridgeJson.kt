package com.gestaobem.hy300remote

import org.json.JSONObject
import org.json.JSONTokener
import java.net.URLEncoder

data class PreviewFrame(
  val dataUrl: String,
  val width: Int,
  val height: Int,
  val power: String,
)

fun invokeUrl(
  baseUrl: String,
  command: String,
): String = "${baseUrl.trimEnd('/')}/invoke/${URLEncoder.encode(command, "UTF-8")}"

fun encodeBridgeBody(args: Map<String, Any>? = null): String {
  val obj = JSONObject()
  if (args != null) {
    for ((key, value) in args) obj.put(key, value)
  }
  return obj.toString()
}

fun parseHostResponse(body: String): String {
  val text = body.trim()
  val obj = parseJsonObject(text)
  val host = obj.opt("host") as? String
  if (host.isNullOrBlank()) {
    throw IllegalArgumentException("resposta host ${JSONObject.quote(text)} sem host texto")
  }
  return host
}

fun parseIntResponse(body: String): Int {
  val text = body.trim()
  return text.toIntOrNull()
    ?: throw IllegalArgumentException("resposta ${JSONObject.quote(text)} não é inteiro")
}

fun parseBooleanResponse(body: String): Boolean =
  when (body.trim()) {
    "true" -> true
    "false" -> false
    else -> throw IllegalArgumentException("resposta ${JSONObject.quote(body.trim())} não é booleano")
  }

fun parseStringResponse(body: String): String {
  val text = body.trim()
  val value =
    try {
      JSONTokener(text).nextValue()
    } catch (err: Exception) {
      throw IllegalArgumentException("resposta ${JSONObject.quote(text)} não é JSON", err)
    }
  return value as? String
    ?: throw IllegalArgumentException("resposta ${JSONObject.quote(text)} não é texto")
}

fun parsePowerResponse(body: String): String {
  val power = parseStringResponse(body)
  if (power != "on" && power != "off") {
    throw IllegalArgumentException("power ${JSONObject.quote(power)} não é on|off")
  }
  return power
}

fun parsePreviewFrameResponse(body: String): PreviewFrame {
  val text = body.trim()
  val obj = parseJsonObject(text)
  val dataUrl =
    obj.opt("dataUrl") as? String
      ?: throw IllegalArgumentException("preview ${JSONObject.quote(text)} sem dataUrl")
  val width = requireFrameInt(obj, "width", text)
  val height = requireFrameInt(obj, "height", text)
  val power = obj.opt("power") as? String
  if (power != "on" && power != "off") {
    throw IllegalArgumentException(
      "preview power ${JSONObject.quote(power ?: "")} não é on|off em ${JSONObject.quote(text)}",
    )
  }
  return PreviewFrame(dataUrl, width, height, power)
}

private fun requireFrameInt(
  obj: JSONObject,
  field: String,
  text: String,
): Int {
  val number = obj.opt(field) as? Number
  val value = number?.toDouble()
  if (value == null || value != Math.rint(value)) {
    throw IllegalArgumentException("preview sem $field inteiro em ${JSONObject.quote(text)}")
  }
  return value.toInt()
}

private fun parseJsonObject(text: String): JSONObject =
  try {
    JSONObject(text)
  } catch (err: Exception) {
    throw IllegalArgumentException("resposta ${JSONObject.quote(text)} não é objeto JSON", err)
  }
