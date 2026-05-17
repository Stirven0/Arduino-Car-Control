# Arduino Firmware

## Build & deploy
```sh
cd arduino_firmware && pio run --target upload
```

## Pinout (L293D Shield R3 + HC-06)

| Pin | Function |
|-----|----------|
| 6 (PWM) | ENA — Motor A speed |
| 7 | IN1 — Motor A direction |
| 4 | IN2 — Motor A direction |
| 8 | IN3 — Motor B direction |
| 9 | IN4 — Motor B direction |
| 5 (PWM) | ENB — Motor B speed |
| 2 | SoftwareSerial RX — HC-06 TX |
| 3 | SoftwareSerial TX — HC-06 RX (via 5V→3.3V divider) |
| A0 | Battery voltage divider |

## Protocol (Bluetooth SPP, newline-delimited)
- `MOT:{L},{R}` — -100..100 each, 0=stop
- `TEL:?` — request battery ADC
- `STOP` — motors off
- Responses: `TEL:BAT,{mV}`, `ACK`
- Watchdog: stops motors after 3s without a command
- Telemetry sent automatically every 5s
