# Arduino Car Control

## Architecture

- **Single APK**, two operation modes selected in Settings: **Control** (Phone 1, sends joystick commands via TCP) and **Receptor** (Phone 2, receives TCP commands, relays to Arduino via Bluetooth SPP, streams camera via MJPEG HTTP).
- Mode persisted in `SharedPreferences` via `network/AppPrefs.java` (key `"app_mode"`, values `"control"` / `"receptor"`).
- Package: `com.aa.arduinocarcontrol`, namespace matches. Java, no Kotlin.

## Mode-specific component activation

| Component | Control | Receptor |
|---|---|---|
| `TcpClient` (network/TcpClient.java) | Connects to Receptor IP:8081, sends `MOT:L,R` commands | Not started |
| `TcpCommandServer` (network/TcpCommandServer.java) | Not started | Port 8081, reads commands, forwards to Bluetooth |
| `CameraStreamingService` (streaming/CameraStreamingService.java) | Not started | Foreground service, serves camera MJPEG on port 8080 |
| `StreamClient` (streaming/StreamClient.java) | Connects to Receptor IP:8080, displays MJPEG feed | Not started |
| `BluetoothConnectionService` (bluetooth/BluetoothConnectionService.java) | Not started | SPP client to HC-06 connected to Arduino Uno |
| `CommandBridge` (network/CommandBridge.java) | Not used | Wires TcpCommandServer → Bluetooth, Bluetooth → TcpCommandServer |
| Joystick UI (game-controls library) | Visible, sends via TcpClient | Hidden |

## Protocol

All over TCP (port 8081) or Bluetooth SPP, newline-delimited:

```
MOT:{left_pct},{right_pct}   → Motor command (-100..100). Sent: joystick vertical axis maps to each motor.
TEL:?                         → Request battery telemetry
STOP                          → Emergency stop (motors off)
TEL:BAT,{mV}                  → Response: battery millivolts
ACK                           → Command acknowledgment
```

## Key files

| Path | Purpose |
|---|---|
| `MainActivity.java` | Mode-aware init, exposes 4 ViewModels + TcpClient |
| `network/TcpClient.java` | TCP client with `volatile Listener` — set listener before or after `connect()` |
| `network/TcpCommandServer.java` | TCP server, reads lines from each connected client, exposes `CommandListener` |
| `network/CommandBridge.java` | Bidirectional relay between TCP server and Bluetooth |
| `network/AppPrefs.java` | SharedPreferences for mode + target IP |
| `streaming/CameraStreamingService.java` | Foreground service, MJPEG HTTP server. Frames injected via `postFrame(byte[])` |
| `streaming/StreamClient.java` | HTTP MJPEG client, parses `--frameboundary` multipart stream |
| `bluetooth/BluetoothConnectionService.java` | SPP client, `connectToDevice(BluetoothDevice)`, `sendData(String)` |
| `streaming/CameraStreamingService.java:postFrame()` | Feed JPEG frames from ImageAnalysis.Analyzer |
| `ui/control/ControlFragment.java` | Dual-mode fragment — joystick listener sends `MOT:L,R` |
| `ui/configuracion/ConfiguracionFragment.java` | Mode selector + conditional UI sections |
| `arduino_firmware/src/main.cpp` | Arduino Uno firmware: L293D Shield R3 pins (ENA=6, IN1=7, IN2=4, IN3=8, IN4=9, ENB=5), HC-06 on SoftwareSerial(2,3), battery ADC on A0 |

## Build

```sh
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-arm64
export ANDROID_HOME=/home/Android
./gradlew assembleDebug
```

APK at `app/build/outputs/apk/debug/app-debug.apk`.

Arduino firmware uses PlatformIO (`arduino_firmware/`):
```sh
cd arduino_firmware && pio run --target upload
```

## Network security

`res/xml/network_security_config.xml` allows cleartext HTTP to any IP (required for 4G MJPEG streaming). Do not restrict to localhost.

## Manifest quirks

- Service `BluetoothConnectionService` was historically misspelled as `BluetoothConnectionServic` in the manifest — corrected. Do not reintroduce the typo.
- `CameraStreamingService` is a foreground service with `foregroundServiceType="camera"`.
- `androidasync` dependency was removed as unused; do not re-add it.

## L293D Shield R3 pinout (Arduino Uno)

```
ENA=6 (PWM), IN1=7, IN2=4   → Motor A (left)
ENB=5 (PWM), IN3=8, IN4=9   → Motor B (right)
HC-06 TX → Pin 2 (SoftwareSerial RX)
HC-06 RX → Pin 3 (SoftwareSerial TX, via 5V→3.3V divider)
Battery ADC → A0
```

## Style notes

- Java only, no Kotlin.
- ViewBinding (`FragmentControlBinding`, `FragmetConfiguracionBinding`) — note `fragmet` typo in config layout filename is intentional.
- `LiveData`/`ViewModel` pattern used throughout.
- Joystick from `com.github.Stirven0:game-controls:0.0.7` (JitPack).
- `onJoystickMoved` values are float -1.0..1.0. ControlFragment converts: `int(leftLY * 100)`.
- Camera frame capture uses `ImageAnalysis.Analyzer` → YUV_420_888 → NV21 → JPEG via `YuvImage.compressToJpeg()` at quality 50.
