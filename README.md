# HY300 Remoto — Kotlin Android

![HY300 Remoto](docs/screenshot.png)

Native Kotlin Android remote for the HY300 projector, tested on a Galaxy S9+ (Android 10).
There is no WebView and no Gradle/AndroidX: the remote is drawn directly on `View`/`Canvas` with the
same dark identity as the Tauri/web remote (`#141110`, key `#26211b`, accent `#f3a468`), and talks
to the local Termux HTTP bridge (`127.0.0.1:18770`, `POST /invoke/<cmd>`).

## Features

- Live 16:9 preview: H.264 stream from the bridge (`GET /stream/preview`, 640×360 via `screenrecord`)
  decoded with `MediaCodec` into a `TextureView`; falls back to the 2 fps `screencap` frame polling
  (`preview_frame`) when the stream fails, retrying every 5 s. Power state in the status pill
  (`conectando…`, `ligado`, `desligado`, `sem conexão`, `falhou: …`) is refreshed by `get_power` polling
  (1 s) while streaming.
- Preview toggle (`Preview da tela` row, green switch): turns the stream and frame fallback off (shows
  `preview desligado`, stops `screenrecord` on the projector and ignores preview taps) and back on while
  the rest of the controls and status keep working.
- Projector sound (`Som do projetor` row, green switch, off by default): streams `GET /stream/audio`
  (PCM stereo s16le 48 kHz from the bridge) into an `AudioTrack` (`USAGE_MEDIA`, `MODE_STREAM`). Independent
  from the preview (keeps playing with the preview off); failures show the error status and retry every 5 s.
- Player row (top of the pad card): previous, rewind (−10 s), play/pause, fast-forward (+10 s), next,
  stop and `Vel` (`KEYCODE_S`: SmartTube speed toggle, or opens its speed list on first use).
- Bridge auto-start inside the app: requests Termux `RUN_COMMAND` permission on first launch and, whenever
  the loopback bridge is unreachable, sends `com.termux.RUN_COMMAND` to `RunCommandService` (background,
  idempotent health check, `setsid node …` in `../hy300-remoto`) with a 5 s retry gate. No shell script needed.
- Automatic projector discovery on boot (`discover_host`): the bridge tries the saved host first, then
  scans the local /24 on ADB port 3268 and confirms `ro.product.model == rk3326_sgo`, saving the new host
  in `host.json`; preview failures re-run discovery (5 s throttle). No manual IP needed.
- Tap on the preview maps to HY300 pixels (letterbox ignored; frame size comes from the bridge).
- Mouse mode: preview drag sends coalesced `DOWN` / `MOVE` / `UP` (`input mouse motionevent`).
- D-pad + OK, Voltar, Home (`CasaActivity`), Power (GPIO rails + dialog dismiss, never KEYCODE_POWER),
  Vol − / Mudo / Vol +, slider 0–15, brightness ±5 (0–100), Tela off / Tela on.
- Host field (`host:porta`, validated) + Salvar; the bridge persists `host.json`.
- Responsive dp layout (caps content at 620 dp, centers on tablets, scrolls on short viewports).
- UI copy in Portuguese; identifiers and repo artifacts in English.

## TDD / Tests

The `core/` module is pure Kotlin/JVM tested with JUnit 4 and
[kotlin-faker](https://github.com/serpro69/kotlin-faker) (fixed seeds). Tests port the
`web/js/*.mjs` goldens (keys, tap, host, volume, brightness, lamp, power, mouse, swipe, preview)
and add audio stream validation, layout, state, bridge JSON/HTTP, client error paths and a
local-socket HTTP transport test. Tests never talk to the projector or the bridge.

```bash
npm test                 # compiles core + tests and runs 100 JUnit tests
./scripts/build-apk.sh   # kotlinc + aapt2 + d8 + apksigner → build/hy300-remoto.apk
npm run ci               # format:check + lint + test
```

## Bridge prerequisite

This app is the Android client. It expects the existing local bridge from `produtos/hy300-remoto`
running on the same phone (Termux), bound to loopback:

```bash
cd ../hy300-remoto
node scripts/remoto-web/start.mjs --bind 127.0.0.1 --port 18770
# or: ./scripts/remoto-web/phone/start.sh --no-open
```

The bridge owns the ADB connection to the HY300 (`192.168.15.7:3268` currently) and executes all
projector commands. Restart the bridge after updating `hy300-remoto` so it exposes `discover_host`,
`GET /stream/preview` and `get_power`. The app connects with `Proxy.NO_PROXY`, so a global `http_proxy`
set by the old WebView watcher cannot hijack loopback traffic. The app package is
`com.gestaobem.hy300remoto.kotlin`, installed side by side with the old WebView app
(`com.gestaobem.hy300remoto`).

## Build and install

```bash
./scripts/build-apk.sh
adb -s <serial> install -r build/hy300-remoto.apk
adb -s <serial> shell am start -n com.gestaobem.hy300remoto.kotlin/.MainActivity
```

Android Studio/Gradle are not required: `scripts/ensure-tools.sh` downloads `android-34.jar`, JUnit 4,
org.json, kotlin-faker (plus icu4j/generex/automaton) and ktlint into `.tools/`, and the build uses
`kotlinc`, `aapt2`, `d8` and `apksigner` (Termux packages `openjdk-17`, `kotlin`, `aapt2`, `d8`,
`apksigner`). The package targets API 29 / minSdk 24 and enables cleartext only for the loopback HTTP
bridge.

## Quality, CI and pre-commit

- `npm run format:check` — Prettier for Markdown, JSON and YAML (Kotlin/XML/shell are excluded in `.prettierignore`).
- `npm run lint` — ktlint 1.5 (`ktlint-cli-all.jar` in `.tools/`, 2-space rules from `.editorconfig`).
- `npm test` — compiles the core and runs the 100 JUnit tests.
- Pre-commit (Husky): `.husky/pre-commit` runs lint, format:check and tests; `npm install` installs the hook.
- GitHub Actions (`.github/workflows/ci.yml`): Node 22 + Java 17 + Kotlin 2.5.0, `npm ci` and the same gate on pushes/PRs to `main`.

## Structure

```
core/src/main/kotlin/com/gestaobem/hy300remote/
  Keys.kt               # pad ids → AOSP keycodes and event codes
  RemoteIntent.kt       # pad id → Key/Home/VolumeAdj/BrightnessDelta/Lamp/TogglePower + player keys
  Tap.kt                # preview contain map → projector pixel (1280×720)
  Host.kt               # host:porta validation with Portuguese errors
  Volume.kt             # STREAM_MUSIC 0–15, stdout parse, slider mapping
  Brightness.kt         # TXCZ 0–100 step 5, parse/nudge
  Lamp.kt               # Lcd_en/Lcd_power + power LED rails, pad on/off
  Power.kt              # GlobalActions focus, combine/next power
  Mouse.kt              # MOVE/DOWN/UP tokens, duplicate-move skip
  Swipe.kt              # wheel delta → vertical ADB swipe plan
  Preview.kt            # 500 ms fallback interval, in-flight lock, status copy, data URL
  PreviewStream.kt      # stream URL/constants, /stream/preview client and shared reply validation
  AudioStream.kt        # /stream/audio URL/constants (stereo 48 kHz s16le) and client
  HttpStreamTransport.kt# loopback GET stream (x-frame dims, abort on close)
  H264NalSplitter.kt    # Annex B chunk splitter that emits complete NAL units
  RetryGate.kt          # 5 s attempt gate for bridge start and stream retries
  RemoteLayout.kt       # pure dp layout + button hit boxes + slider geometry + preview viewport
  RemoteState.kt        # immutable state and frame/status/live-video transitions
  BridgeJson.kt         # invoke URL/body encoders and response parsers
  BridgeClient.kt       # typed bridge contract (get_host, send_key, preview_frame, get_power, …)
  HttpBridgeTransport.kt# HttpURLConnection client on loopback (Proxy.NO_PROXY)
  BridgeLaunch.kt       # Termux RUN_COMMAND bridge auto-start command
core/src/test/kotlin/com/gestaobem/hy300remote/
  20 *Test.kt classes + TestFaker.kt (kotlin-faker seeds)
app/src/main/kotlin/com/gestaobem/hy300remoto/kotlin/
  MainActivity.kt            # lifecycle, boot, executors, mouse/volume coalescing, TextureView + canvas layering
  PreviewCoordinator.kt      # stream lifecycle/retry, live power poll, fallback frame loop and bitmap decode
  PreviewStreamPlayer.kt     # MediaCodec H.264 decoder feeding the TextureView surface
  AudioStreamPlayer.kt       # AudioTrack PCM stereo 48 kHz player fed by GET /stream/audio
  SoundCoordinator.kt        # sound stream lifecycle, 5 s retry gate and error reporting
  BridgeLauncher.kt          # Termux RUN_COMMAND intent that starts the local bridge
  RemoteView.kt              # state, layout, touch, scroll, slider drag, mouse gesture, preview viewport callback
  RemotePalette.kt           # colors and layout constants
  RemotePainting.kt          # box/text/key/icon-label primitives
  RemoteIcons.kt             # Canvas icons (arrows, back, home, power, speaker, sound, sun, screen, mouse)
  RemoteChromePainting.kt    # header, background hole, preview fallback bitmap, host row, hint
  RemoteControlsPainting.kt  # pad card, D-pad, transport, volume/brightness/screen/pointer
  HostDialog.kt              # host editor dialog with validation error
app/src/main/res/…           # icon and app name
scripts/                     # ensure-tools, env, lint, test, build-apk, ci
.github/workflows/           # CI
AGENTS.md                    # agent-facing rules, commands and caveats
```

## Identity

- Background `#141110`; surface `#1b1714`; key `#26211b`; pressed `#322b22`.
- Ink `#f4efe6`; dim `#c4b8aa`; lines `#3a332a` / `#52473a`; accent `#f3a468`; ok `#a3d47f`.
- Preview pill shows `ligado`/`desligado`; mouse mode paints the preview border green.
