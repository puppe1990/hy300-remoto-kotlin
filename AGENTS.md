# AGENTS

Native Kotlin Android remote for the HY300 projector. Pure Kotlin `core/` (TDD with JUnit + kotlin-faker)

- Canvas-drawn `app/` UI. No Gradle, AndroidX, Compose, or WebView. The app talks to the local Termux
  HTTP bridge from `produtos/hy300-remoto` (`http://127.0.0.1:18770`, `POST /invoke/<cmd>`,
  `GET /stream/preview` H.264 and `GET /stream/audio` PCM stereo 48 kHz).

## Commands

- `npm test` / `./scripts/test.sh` — compile core and run all JUnit tests (single headless command).
- `npm run lint` — ktlint 1.5 (2 spaces, 120 cols via `.editorconfig`).
- `npm run format` / `npm run format:check` — Prettier for Markdown, JSON, YAML.
- `npm run ci` — format:check + lint + tests; run before commit (hook + GitHub Actions mirror this gate).
- `./scripts/build-apk.sh` — kotlinc + aapt2 + d8 + apksigner → `build/hy300-remoto.apk`.
- `adb -s <serial> install -r build/hy300-remoto.apk && adb -s <serial> shell am start -n com.gestaobem.hy300remoto.kotlin/.MainActivity`

## Code rules

- Functions 4–20 lines; files under 500 lines (target 200–300). Split by responsibility, not by layer alone.
- One responsibility per module; names specific and greppable (avoid `Manager`, `Handler`, `util`).
- Explicit types on public boundaries. No `any`-style maps of strings where a sealed class/data class fits.
- Early returns over nested blocks; max ~2 control-flow indentation levels.
- Do not duplicate drawing/parsing logic; share helpers (`RemotePainting.kt`, `BridgeJson.kt`).
- Comments only WHY/provenance. Keep existing intent comments; never add obvious restating comments.
- Error messages include offending value/context. Parse failures return null/fallback only at boundaries.
- Use `2` space indent; never hand-format — run `npm run lint` and `npm run format`.

## TDD and tests

- Logic belongs in `core/` and is test-driven: write/adjust JUnit first, then implementation.
- External I/O is injected: `BridgeTransport` (tests use `FakeTransport`), `HttpBridgeTransport` is tested
  against a local `ServerSocket`. Never call the projector or the real bridge in tests.
- Faker: `kotlin-faker` (`io.github.serpro69:kotlin-faker:1.16.2`) with `Faker(fakerConfig { randomSeed = … })`
  via `seededFaker()` in `TestFaker.kt`. Tests must be deterministic and offline.
- Port goldens from `produtos/hy300-remoto/web/js/*.mjs` (keys, tap, host, volume, brightness, lamp, power,
  mouse, swipe, preview) — keep them equal when editing either side.
- Rendering/layout changes: `npm test && ./scripts/build-apk.sh`, then install on device and check portrait.
- Keep `scripts/test.sh` as the one-command test entry point and update README test counts when adding tests.

## Structure

- `core/src/main/kotlin/com/gestaobem/hy300remote/`: `Keys.kt`, `RemoteIntent.kt`, `Tap.kt`, `Host.kt`,
  `Volume.kt`, `Brightness.kt`, `Lamp.kt`, `Power.kt`, `Mouse.kt`, `Swipe.kt`, `Preview.kt`,
  `PreviewStream.kt`, `AudioStream.kt`, `HttpStreamTransport.kt`, `H264NalSplitter.kt`, `RetryGate.kt`,
  `RemoteLayout.kt`, `RemoteState.kt`, `BridgeJson.kt`, `BridgeClient.kt`, `HttpBridgeTransport.kt`,
  `BridgeLaunch.kt`.
- `core/src/test/kotlin/com/gestaobem/hy300remote/`: 20 JUnit test classes + `TestFaker.kt`.
- `app/src/main/kotlin/com/gestaobem/hy300remoto/kotlin/`:
  - `MainActivity.kt` — lifecycle, boot, command/preview executors, mouse MOVE coalescing (50 ms) and
    volume slider coalescing (50 ms), reconnect on preview failure, bridge auto-start via `RUN_COMMAND`
    on failure (5 s `RetryGate`), `TextureView` behind transparent-preview-hole `RemoteView`.
  - `PreviewCoordinator.kt` — stream lifecycle/retry gate, `get_power` poll (1 s) while live, fallback
    `preview_frame` loop (500 ms, `InFlightLock`) and base64 PNG bitmap decode.
  - `PreviewStreamPlayer.kt` — `MediaCodec` H.264 decoder fed by `H264NalSplitter` into the TextureView
    surface; first rendered frame flips `liveVideo`.
  - `AudioStreamPlayer.kt` — `AudioTrack` (`USAGE_MEDIA`/`CONTENT_TYPE_MUSIC`, `MODE_STREAM`, PCM 16-bit
    stereo 48 kHz) fed by `GET /stream/audio`; closing stops the stream.
  - `SoundCoordinator.kt` — sound stream lifecycle, 5 s retry gate, error reporting and bridge-ready restart.
  - `BridgeLauncher.kt` — Termux `RUN_COMMAND` intent (`com.termux.app.RunCommandService`, background) and
    `com.termux.permission.RUN_COMMAND` runtime request.
  - `RemoteView.kt` — state, layout, touch/scroll, slider drag, preview tap/mouse gesture, callbacks,
    preview viewport for placing the video surface.
  - `RemotePalette.kt`, `RemotePainting.kt`, `RemoteIcons.kt`, `RemoteChromePainting.kt`,
    `RemoteControlsPainting.kt`, `HostDialog.kt` — Canvas renderers and host editor.
- Centralize colors in `RemotePalette.kt`; bridge URL/port constant in core `BridgeLaunch.kt`
  (`BRIDGE_LOOPBACK_URL`, `BRIDGE_PORT`).

## HY300 caveats (server side lives in `hy300-remoto`)

- Never send `KEYCODE_POWER`: it opens Android shutdown and a second press kills the LAN DNS. Power goes through
  `toggle_power` (Lcd_en + Lcd_power GPIO + power LED, dismiss `LegacyGlobalActions` with tap 640,80).
- Home is `send_home` (`am start -n com.lifetv.app/.CasaActivity`), not keyevent 3.
- Volume is `cmd media_session volume --stream 3` (`send_volume` raise/lower, `set_volume` 0–15), not keyevent 24/25.
- Brightness is `nudge_brightness` (persist.vendor.brightness.main 0–100 step 5 + testgamma), not keyevent.
- Preview: live H.264 from `GET /stream/preview` (640×360, `screenrecord --output-format=h264`, 2 Mbps,
  restarted every 175 s by the bridge) decoded by `MediaCodec` into a `TextureView` positioned on the
  preview box (video surface is clipped rounded and shows through a hole in `RemoteView`; `RemoteView`
  stays on top for touch). Fallback is raw `screencap` at 2 fps: `preview_frame` returns
  `{dataUrl, width, height, power}`, one frame at a time (`InFlightLock`); failure keeps the last bitmap
  and re-runs `discover_host` (5 s throttle). Stream retries use a 5 s `RetryGate` and fall back to frame
  polling while disconnected. Tap mapping keeps HY300 1280×720 (`state.screen` never takes the 640×360
  stream size). Power status while streaming comes from `get_power` every 1 s.
- Preview toggle (`preview_toggle`, "Preview da tela" row between Tela and Toque, green switch): flips
  `state.previewOn`; off stops stream + fallback (encoder `screenrecord` dies on client close), paints
  `preview desligado`, exits mouse gesture and ignores taps on the visor; on resets the stream gate and
  restarts the stream. Other controls/status keep working with the preview off.
- Sound (`sound_toggle`, "Som do projetor" row between Preview and Toque, green switch, default off) is
  independent from the preview: flips `state.soundOn`, starts/stops `GET /stream/audio` (PCM stereo s16le
  48 kHz, `audio/L16`, server passes `REMOTE_SUBMIX` stereo through and injects silence when the projector is
  quiet) into an `AudioTrack`. First bytes take ~4.5 s (the bridge's `app_process` boot) within the 10 s
  read timeout; failures show the error status and retry every 5 s, and the stream restarts on resume or
  when the bridge becomes ready.
- Player row (top of the pad card, 7 keys): `prev` 88, `rew` 89 (~−10 s in SmartTube), `play_pause` 85,
  `ff` 90 (~+10 s), `next` 87, `stop` 86 (SmartTube exits playback to Casa), `speed` 47 (`KEYCODE_S`:
  SmartTube speed toggle, or opens its speed list when last speed is 1x; SmartTube's S→speed remap is on
  by default). All go through `send_key`; `cmd media_session dispatch` fails on this Android 12 build
  (`packageName may not be empty`), so keep `input keyevent`.
- Auto-discovery: boot calls `discover_host` (bridge tries the saved host first, then scans the local /24 on
  port 3268 and verifies `ro.product.model == rk3326_sgo`); the found host is saved to `host.json` and
  returned. Restart the bridge to load `scripts/remoto-web/discover.mjs` from `../hy300-remoto`.
- Mouse mode is session-only (not persisted); Esc is not available on phone; leaving mouse mode sends the held UP.
- Host validation is `host:porta` with port 1–65535; `set_host` persists through the bridge (`host.json`).
- Loopback HTTP uses `Proxy.NO_PROXY` and the manifest sets `usesCleartextTraffic="true"`.
- Bridge URL is `http://127.0.0.1:18770` (same phone as Termux). The app starts the bridge itself: when a
  command/preview fails it requests `com.termux.permission.RUN_COMMAND` (runtime dialog) and sends
  `com.termux.RUN_COMMAND` to `com.termux.app.RunCommandService` with `BACKGROUND=true`, workdir
  `HY300_REMOTO_WORKDIR` (`../hy300-remoto`), bash `-c` running an idempotent curl health check and
  `setsid node scripts/remoto-web/start.mjs --bind 127.0.0.1 --port 18770`. Retry gate is 5 s; no runit
  service or boot script is needed.
- Package `com.gestaobem.hy300remoto.kotlin` is installed side by side with the old WebView
  `com.gestaobem.hy300remoto`; the old watcher only watches the old package.
