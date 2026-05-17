/*
 * Arduino Car Control - Firmware
 *
 * Arduino Uno + L293D Motor Shield R3 + HC-06 Bluetooth
 *
 * Pines L293D Shield R3:
 *   ENA=6, IN1=7, IN2=4  (Motor A - izquierdo)
 *   ENB=5, IN3=8, IN4=9  (Motor B - derecho)
 *
 * HC-06 Bluetooth:
 *   TX → Pin 2 (SoftwareSerial RX)
 *   RX → Pin 3 (SoftwareSerial TX) via divisor 5V→3.3V
 *
 * Batería: A0 (divisor de voltaje)
 */

#include <Arduino.h>
#include <SoftwareSerial.h>

// ======================== PINOUT ========================
// Motor A (izquierdo)
#define ENA 6
#define IN1 7
#define IN2 4

// Motor B (derecho)
#define ENB 5
#define IN3 8
#define IN4 9

// HC-06 Bluetooth
#define BT_TX 2  // HC-06 TX → Arduino pin 2 (SoftwareSerial RX)
#define BT_RX 3  // HC-06 RX → Arduino pin 3 (SoftwareSerial TX)

// Batería ADC
#define BAT_PIN A0

// ======================== CONSTANTES ========================
#define SERIAL_BAUD 9600
#define BT_BAUD 9600

// Divisor de voltaje: R1=100k, R2=27k  →  factor = (100+27)/27 = 4.7
// Ajusta según tu divisor
#define VOLTAGE_DIVIDER 4.7f

// Referencia ADC: 5V / 1024 pasos
#define ADC_REF 5.0f
#define ADC_STEPS 1024.0f

#define TELEMETRY_INTERVAL 5000  // ms entre envíos de telemetría
#define WATCHDOG_TIMEOUT 3000    // ms sin comando → STOP

// ======================== GLOBALES ========================
SoftwareSerial bt(BT_TX, BT_RX);

unsigned long lastCommandTime = 0;
unsigned long lastTelemetryTime = 0;

int currentLeftPct = 0;
int currentRightPct = 0;

// ======================== PROTOTIPOS ========================
void processCommand(String cmd);
void setMotorA(int pct);
void setMotorB(int pct);
void stopMotors();
void sendTelemetry();
float readBatteryVoltage();

// ======================== SETUP ========================
void setup() {
    Serial.begin(SERIAL_BAUD);
    bt.begin(BT_BAUD);

    // Pines motor A
    pinMode(ENA, OUTPUT);
    pinMode(IN1, OUTPUT);
    pinMode(IN2, OUTPUT);

    // Pines motor B
    pinMode(ENB, OUTPUT);
    pinMode(IN3, OUTPUT);
    pinMode(IN4, OUTPUT);

    // Batería
    pinMode(BAT_PIN, INPUT);

    // Estado inicial
    digitalWrite(IN1, LOW);
    digitalWrite(IN2, LOW);
    digitalWrite(IN3, LOW);
    digitalWrite(IN4, LOW);
    analogWrite(ENA, 0);
    analogWrite(ENB, 0);

    Serial.println("Arduino Car Control iniciado");
    bt.println("ACK");
}

// ======================== LOOP PRINCIPAL ========================
void loop() {
    // Leer comandos desde Bluetooth
    while (bt.available()) {
        String cmd = bt.readStringUntil('\n');
        cmd.trim();
        if (cmd.length() > 0) {
            processCommand(cmd);
            lastCommandTime = millis();
        }
    }

    // Leer comandos desde Serial (USB, para debug)
    while (Serial.available()) {
        String cmd = Serial.readStringUntil('\n');
        cmd.trim();
        if (cmd.length() > 0) {
            processCommand(cmd);
            lastCommandTime = millis();
        }
    }

    // Watchdog: si no hay comando por WATCHDOG_TIMEOUT, detener motores
    if (millis() - lastCommandTime > WATCHDOG_TIMEOUT) {
        if (currentLeftPct != 0 || currentRightPct != 0) {
            stopMotors();
        }
    }

    // Telemetría periódica
    if (millis() - lastTelemetryTime > TELEMETRY_INTERVAL) {
        sendTelemetry();
        lastTelemetryTime = millis();
    }
}

// ======================== PROCESADOR DE COMANDOS ========================
void processCommand(String cmd) {
    if (cmd.startsWith("MOT:")) {
        // MOT:left_pct,right_pct   →  MOT:75,-30
        String values = cmd.substring(4);
        int comma = values.indexOf(',');
        if (comma > 0) {
            int left = values.substring(0, comma).toInt();
            int right = values.substring(comma + 1).toInt();

            left = constrain(left, -100, 100);
            right = constrain(right, -100, 100);

            currentLeftPct = left;
            currentRightPct = right;

            setMotorA(left);
            setMotorB(right);
        }
        bt.println("ACK");
    }
    else if (cmd.equals("STOP")) {
        stopMotors();
        bt.println("ACK");
    }
    else if (cmd.equals("TEL:?")) {
        sendTelemetry();
    }
    else {
        // Comando no reconocido, ignorar
    }
}

// ======================== CONTROL DE MOTORES ========================
void setMotorA(int pct) {
    // pct: -100 (atrás) a 100 (adelante)
    int speed = map(abs(pct), 0, 100, 0, 255);
    speed = constrain(speed, 0, 255);

    if (pct > 0) {
        digitalWrite(IN1, HIGH);
        digitalWrite(IN2, LOW);
    } else if (pct < 0) {
        digitalWrite(IN1, LOW);
        digitalWrite(IN2, HIGH);
    } else {
        digitalWrite(IN1, LOW);
        digitalWrite(IN2, LOW);
    }
    analogWrite(ENA, speed);
}

void setMotorB(int pct) {
    int speed = map(abs(pct), 0, 100, 0, 255);
    speed = constrain(speed, 0, 255);

    if (pct > 0) {
        digitalWrite(IN3, HIGH);
        digitalWrite(IN4, LOW);
    } else if (pct < 0) {
        digitalWrite(IN3, LOW);
        digitalWrite(IN4, HIGH);
    } else {
        digitalWrite(IN3, LOW);
        digitalWrite(IN4, LOW);
    }
    analogWrite(ENB, speed);
}

void stopMotors() {
    currentLeftPct = 0;
    currentRightPct = 0;

    digitalWrite(IN1, LOW);
    digitalWrite(IN2, LOW);
    digitalWrite(IN3, LOW);
    digitalWrite(IN4, LOW);
    analogWrite(ENA, 0);
    analogWrite(ENB, 0);
}

// ======================== TELEMETRÍA ========================
void sendTelemetry() {
    float volts = readBatteryVoltage();
    int mV = (int)(volts * 1000);

    bt.print("TEL:BAT,");
    bt.println(mV);
}

float readBatteryVoltage() {
    int raw = analogRead(BAT_PIN);
    float volts = (raw / ADC_STEPS) * ADC_REF * VOLTAGE_DIVIDER;
    return volts;
}
