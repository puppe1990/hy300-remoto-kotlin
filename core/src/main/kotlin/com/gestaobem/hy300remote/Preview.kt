package com.gestaobem.hy300remote

const val PREVIEW_INTERVAL_MS = 500L
const val PNG_DATA_PREFIX = "data:image/png;base64,"

class InFlightLock {
  private var inFlight = false

  val isInFlight: Boolean
    get() = inFlight

  fun tryAcquire(): Boolean {
    if (inFlight) return false
    inFlight = true
    return true
  }

  fun release() {
    inFlight = false
  }
}

enum class StatusKind {
  CONNECTING,
  CONNECTED,
  DISCONNECTED,
  OFF,
  ERROR,
}

fun statusCopy(
  kind: StatusKind,
  detail: String? = null,
): String =
  when (kind) {
    StatusKind.CONNECTING -> "conectando…"
    StatusKind.CONNECTED -> "ligado"
    StatusKind.DISCONNECTED -> "sem conexão"
    StatusKind.OFF -> "desligado"
    StatusKind.ERROR -> "falhou: ${detail?.takeIf { it.isNotBlank() } ?: "erro desconhecido"}"
  }

fun previewSize(
  width: Int,
  height: Int,
): ScreenSize = if (width > 0 && height > 0) ScreenSize(width, height) else HY300_SCREEN

fun dataUrlPayload(dataUrl: String?): String? {
  if (dataUrl == null || !dataUrl.startsWith(PNG_DATA_PREFIX)) return null
  val payload = dataUrl.removePrefix(PNG_DATA_PREFIX)
  return payload.takeIf { it.isNotEmpty() }
}
