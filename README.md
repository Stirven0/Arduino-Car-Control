# Arduino Car Control

Control remoto para auto Arduino con dos teléfonos Android vía TCP/IP + Bluetooth.

## Arquitectura

Una sola APK con dos modos seleccionables desde Ajustes:

```
┌─────────────────────┐          TCP (4G/WiFi)          ┌─────────────────────┐
│   Teléfono Control  │ ──────────────────────────────→ │  Teléfono Receptor  │
│                     │   Puerto 8081: MOT:L,R, STOP     │                     │
│  Joystick → TcpClient│  ←──────────────────────────── │  TcpCommandServer   │
│                     │   TEL:BAT,mV, ACK               │         ↓           │
│  StreamClient ←──── │  Puerto 8080: MJPEG video       │  Bluetooth SPP      │
│                     │                                  │  (HC-06)            │
└─────────────────────┘                                  │         ↓           │
                                                         │  Arduino Uno       │
                                                         │  + L293D Shield R3 │
                                                         └─────────────────────┘
```

### Modo Control (Phone 1)
- Joystick envía comandos `MOT:L,R` vía TCP al Receptor
- Recibe y muestra video MJPEG desde el Receptor
- Muestra telemetría de batería

### Modo Receptor (Phone 2)
- Servidor TCP en puerto 8081
- Cámara → streaming MJPEG en puerto 8080
- Bluetooth SPP → HC-06 → Arduino
- Relay bidireccional: TCP ↔ Bluetooth

## Hardware

| Componente | Especificación |
|---|---|
| Microcontrolador | Arduino Uno (o compatible) |
| Shield motor | L293D Motor Shield R3 |
| Bluetooth | HC-06 (esclavo) |
| Motores | 2× DC con ruedas |
| Batería | Lipo 2S 7.4V o similar |
| Teléfonos | 2× Android 10+ (minSdk 29) |

### Conexiones L293D Shield R3

El shield se monta directamente sobre el Arduino Uno. Pinout usado:

```
ENA=6 (PWM), IN1=7, IN2=4   → Motor A (izquierdo)
ENB=5 (PWM), IN3=8, IN4=9   → Motor B (derecho)
```

### HC-06 Bluetooth

```
HC-06 TX → Pin 2 (SoftwareSerial RX)
HC-06 RX → Pin 3 (SoftwareSerial TX, vía divisor 5V→3.3V)
```

> **Importante:** El HC-06 funciona a 3.3V. Usa un divisor resistivo (ej. 1kΩ + 2.2kΩ) en la línea TX del Arduino (pin 3 → HC-06 RX).

### Batería

```
Batería (+) → Divisor resistivo → A0
Batería (-)  → GND (común con Arduino)
```

El divisor por defecto en firmware: 100kΩ + 27kΩ (factor 4.7). Ajusta `VOLTAGE_DIVIDER` en `main.cpp` según tu divisor.

## Build

### APK Android

```sh
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-arm64
export ANDROID_HOME=/home/Android
./gradlew assembleDebug
```

APK generado en: `app/build/outputs/apk/debug/app-debug.apk`

### Firmware Arduino

Requiere [PlatformIO](https://platformio.org/):

```sh
cd arduino_firmware
pio run --target upload
```

O desde Arduino IDE: abre `arduino_firmware/src/main.cpp`, selecciona placa "Arduino Uno", programador "AVRISP mkII", y sube.

## Primeros pasos

### 1. Preparar el hardware

1. Monta el L293D Shield R3 sobre el Arduino Uno
2. Conecta los motores DC a los bornes del shield (Motor A = izquierdo, Motor B = derecho)
3. Conecta el HC-06:
   - HC-06 TX → Pin 2 (Arduino)
   - HC-06 RX → Pin 3 (Arduino) con divisor 5V→3.3V
   - HC-06 VCC → 5V
   - HC-06 GND → GND
4. Conecta la batería al pin A0 con divisor de voltaje
5. Alimenta el Arduino (USB o batería)
6. Sube el firmware

### 2. Instalar la APK en ambos teléfonos

```sh
# Copiar a cada teléfono y abrir el archivo para instalar
adb install app/build/outputs/apk/debug/app-debug.apk
```

### 3. Configurar

**Teléfono Receptor:**
1. Abre la app → Ajustes
2. Activa "Modo Receptor"
3. Activa "Cámara" y "Bluetooth"
4. Selecciona el HC-06 de la lista de dispositivos Bluetooth emparejados
5. Vuelve a la pantalla principal — deberías ver la previsualización de la cámara

**Teléfono Control:**
1. Abre la app → Ajustes
2. Selecciona "Modo Control"
3. Ingresa la IP del teléfono Receptor
4. Activa "Conectar"
5. Vuelve a la pantalla principal — deberías ver el joystick y el video en vivo

### 4. Conducir

- Usa los joysticks para controlar los motores
  - Joystick izquierdo → motor izquierdo (eje vertical)
  - Joystick derecho → motor derecho (eje vertical)
- Valores: -100 (atrás) a 100 (adelante), 0 = detenido
- El botón STOP detiene ambos motores

## Protocolo

Todo el texto es newline-delimited (`\n`).

### Comandos (Control → Receptor → Arduino)

| Comando | Formato | Ejemplo | Descripción |
|---|---|---|---|
| Motor | `MOT:{L},{R}` | `MOT:75,-30` | Velocidad motor izquierdo y derecho (-100..100) |
| Stop | `STOP` | `STOP` | Detener ambos motores |
| Telemetría | `TEL:?` | `TEL:?` | Solicitar voltaje de batería |

### Respuestas (Arduino → Receptor → Control)

| Respuesta | Formato | Ejemplo | Descripción |
|---|---|---|---|
| Batería | `TEL:BAT,{mV}` | `TEL:BAT,4850` | Voltaje en milivoltios |
| ACK | `ACK` | `ACK` | Confirmación de comando |

### TCP (Control ↔ Receptor)
- Puerto 8081 para comandos de joystick
- Puerto 8080 para streaming MJPEG (HTTP multipart/x-mixed-replace, boundary `--frameboundary`)

### Bluetooth (Receptor ↔ Arduino)
- SPP, baud rate 9600
- UUID: `00001101-0000-1000-8000-00805F9B34FB` (SPP estándar)

## Seguridad de red

La app permite HTTP cleartext a cualquier IP (`network_security_config.xml`). Esto es necesario para streaming MJPEG sobre 4G. Para uso solo en LAN local, puedes restringirlo a IPs locales modificando `res/xml/network_security_config.xml`.

## Estructura del proyecto

```
app/src/main/java/com/aa/arduinocarcontrol/
├── MainActivity.java          # Punto de entrada, init mode-aware
├── MyApp.java                 # Application, crash handler global
├── DrawerViewModel.java       # Estado del navigation drawer
├── JoystickTcpViewModel.java  # ViewModel del servidor TCP (Receptor)
├── CameraStreamingViewModel.java  # ViewModel del streaming
├── StreamClientViewModel.java # ViewModel del cliente MJPEG
├── BluetoothViewModel.java    # ViewModel del Bluetooth
├── bluetooth/
│   ├── BluetoothManager.java           # Lifecycle del adaptador BT
│   └── BluetoothConnectionService.java # Cliente SPP
├── network/
│   ├── AppPrefs.java         # SharedPreferences (modo, IP)
│   ├── TcpClient.java        # Cliente TCP (Control)
│   ├── TcpCommandServer.java # Servidor TCP (Receptor)
│   └── CommandBridge.java    # Relay TCP ↔ Bluetooth
├── streaming/
│   ├── CameraStreamingService.java  # Servidor MJPEG foreground
│   └── StreamClient.java            # Cliente MJPEG
└── ui/
    ├── control/
    │   └── ControlFragment.java     # Joystick + video + telemetría
    └── configuracion/
        └── ConfiguracionFragment.java  # Ajustes (modo, IP, BT, cámara)

arduino_firmware/
├── platformio.ini
└── src/main.cpp               # Firmware Arduino Uno
```

## Solución de problemas

| Problema | Causa posible | Solución |
|---|---|---|
| No conecta TCP | IP incorrecta | Verifica la IP del Receptor en Ajustes |
| No conecta TCP | Firewall | Asegura que ambos teléfonos permiten conexiones entrantes |
| Sin video MJPEG | Cámara no activada | Activa "Cámara" en Ajustes del Receptor |
| Sin video MJPEG | Puerto 8080 bloqueado | Verifica que ningún servicio ocupa el puerto |
| Arduino no responde | HC-06 no emparejado | Empareja HC-06 desde Ajustes BT de Android |
| Arduino no responde | Baud rate incorrecto | El firmware usa 9600 baud |
| Ruido en motores | Pines PWM incorrectos | Verifica ENA=6, ENB=5 |
| Watchdog detiene motores | Señal débil | El Arduino para motores si no recibe comando en 3s |
| Voltaje batería erróneo | Divisor incorrecto | Ajusta `VOLTAGE_DIVIDER` en `main.cpp` |

## Dependencias

### Android (Gradle)
- CameraX 1.3.0
- Material 1.12.0
- Navigation 2.5.3
- AppCompat 1.7.1
- ConstraintLayout 2.2.1
- Lifecycle (LiveData + ViewModel) 2.6.2
- game-controls 0.0.7 (JitPack)
- crash-handler 0.0.3 (JitPack)

### Arduino (PlatformIO)
- framework-arduino (AVR)
- SoftwareSerial (built-in)
