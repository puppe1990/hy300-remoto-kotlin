package com.gestaobem.hy300remote

data class RemoteState(
  val host: String = DEFAULT_HOST,
  val status: StatusKind = StatusKind.CONNECTING,
  val statusDetail: String? = null,
  val volume: Int = 10,
  val brightness: Int = BRIGHTNESS_DEFAULT,
  val mouseOn: Boolean = false,
  val previewDataUrl: String? = null,
  val screen: ScreenSize = HY300_SCREEN,
  val liveVideo: Boolean = false,
  val previewOn: Boolean = true,
  val soundOn: Boolean = false,
) {
  fun withStatus(
    kind: StatusKind,
    detail: String? = null,
  ): RemoteState = copy(status = kind, statusDetail = detail)

  fun withHost(host: String): RemoteState = copy(host = host)

  fun withVolume(value: Int): RemoteState = copy(volume = clampVolume(value))

  fun withBrightness(value: Int): RemoteState = copy(brightness = clampBrightness(value))

  fun withMouse(on: Boolean): RemoteState = copy(mouseOn = on)

  fun withLiveVideo(on: Boolean): RemoteState = copy(liveVideo = on)

  fun withPreview(on: Boolean): RemoteState = copy(previewOn = on)

  fun togglePreview(): RemoteState = copy(previewOn = !previewOn)

  fun withSound(on: Boolean): RemoteState = copy(soundOn = on)

  fun toggleSound(): RemoteState = copy(soundOn = !soundOn)

  fun toggleMouse(): RemoteState = copy(mouseOn = !mouseOn)

  fun withFrame(frame: PreviewFrame): RemoteState =
    copy(
      previewDataUrl = frame.dataUrl.takeIf { it.isNotEmpty() } ?: previewDataUrl,
      screen = previewSize(frame.width, frame.height),
      status = if (frame.power == "off") StatusKind.OFF else StatusKind.CONNECTED,
      statusDetail = null,
    )

  fun statusText(): String = statusCopy(status, statusDetail)
}
