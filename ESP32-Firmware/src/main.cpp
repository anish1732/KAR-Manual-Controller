
#include <Arduino.h>
#include <WiFi.h>
#include <WebSocketsServer.h>
#include <ESP32Servo.h>
#include <WiFiUdp.h>

// =============================================
// WIFI SETTINGS
// =============================================

const char* WIFI_SSID = "YOUR_WIFI_NAME";
const char* WIFI_PASSWORD = "YOUR_WIFI_PASSWORD";

// =============================================
// HARDWARE PINS
// =============================================

#define MOTOR_IN1 25
#define MOTOR_IN2 26
#define MOTOR_SLEEP 27
#define STEERING_SERVO_PIN 32

// =============================================
// STEERING CALIBRATION
// =============================================

const int SERVO_CENTER = 80;
const int SERVO_LEFT = 50;
const int SERVO_RIGHT = 110;

// =============================================
// SAFETY SETTINGS
// =============================================

const unsigned long COMMAND_TIMEOUT = 1000;
const unsigned long WIFI_TIMEOUT = 20000;

unsigned long lastCommandTime = 0;

bool clientConnected = false;
bool timeoutTriggered = false;
bool wifiWasConnected = false;

// =============================================
// CURRENT CONTROL VALUES
// =============================================

int currentThrottle = 0;
int currentSteering = 0;

// =============================================
// NETWORK OBJECTS
// =============================================

WiFiUDP discoveryUDP;

const unsigned int DISCOVERY_PORT = 4210;

WebSocketsServer webSocket = WebSocketsServer(81);

// =============================================
// SERVO OBJECT
// =============================================

Servo steeringServo;

// =============================================
// MOTOR CONTROL
// =============================================

void stopMotor() {

    currentThrottle = 0;

    // Disable motor driver first
    digitalWrite(MOTOR_SLEEP, LOW);

    // Set both motor inputs LOW
    digitalWrite(MOTOR_IN1, LOW);
    digitalWrite(MOTOR_IN2, LOW);
}

void setThrottle(int percentage) {

    percentage = constrain(percentage, 0, 100);

    if (percentage == 0) {
        stopMotor();
        return;
    }

    int pwm = map(percentage, 0, 100, 0, 255);

    // Disable driver while configuring inputs
    digitalWrite(MOTOR_SLEEP, LOW);

    // Configure forward direction
    digitalWrite(MOTOR_IN2, LOW);

    // Apply PWM to IN1
    analogWrite(MOTOR_IN1, pwm);

    // Enable motor driver
    digitalWrite(MOTOR_SLEEP, HIGH);

    currentThrottle = percentage;
}

// =============================================
// STEERING CONTROL
// =============================================

void setSteering(int angle) {

    angle = constrain(angle, -540, 540);

    currentSteering = angle;

    int servoPosition;

    if (angle < 0) {

        servoPosition = map(
            angle,
            -540,
            0,
            SERVO_LEFT,
            SERVO_CENTER
        );

    } else {

        servoPosition = map(
            angle,
            0,
            540,
            SERVO_CENTER,
            SERVO_RIGHT
        );
    }

    servoPosition = constrain(
        servoPosition,
        SERVO_LEFT,
        SERVO_RIGHT
    );

    steeringServo.write(servoPosition);
}

// =============================================
// UDP DISCOVERY
// =============================================

void handleDiscovery() {

    int packetSize = discoveryUDP.parsePacket();

    if (packetSize <= 0) {
        return;
    }

    char packet[64];

    int len = discoveryUDP.read(
        packet,
        sizeof(packet) - 1
    );

    if (len <= 0) {
        return;
    }

    packet[len] = '\0';

    if (String(packet) == "KAR_DISCOVER") {

        String response =
            "KAR_MANUAL|" +
            WiFi.localIP().toString() +
            "|81";

        discoveryUDP.beginPacket(
            discoveryUDP.remoteIP(),
            discoveryUDP.remotePort()
        );

        discoveryUDP.print(response);

        discoveryUDP.endPacket();

        Serial.println("Discovery request answered");
    }
}

// =============================================
// WEBSOCKET EVENTS
// =============================================

void webSocketEvent(
    uint8_t clientNumber,
    WStype_t type,
    uint8_t* payload,
    size_t length
) {

    switch (type) {

        // -------------------------------------
        // CLIENT CONNECTED
        // -------------------------------------

        case WStype_CONNECTED:

            clientConnected = true;
            timeoutTriggered = false;

            lastCommandTime = millis();

            stopMotor();
            setSteering(0);

            Serial.println(
                "Android controller connected"
            );

            break;

        // -------------------------------------
        // CLIENT DISCONNECTED
        // -------------------------------------

        case WStype_DISCONNECTED:

            clientConnected = false;

            stopMotor();
            setSteering(0);

            Serial.println(
                "Controller disconnected - SAFE STOP"
            );

            break;

        // -------------------------------------
        // TEXT COMMANDS
        // -------------------------------------

        case WStype_TEXT: {

            String command;

            for (size_t i = 0; i < length; i++) {
                command += (char)payload[i];
            }

            command.trim();

            // HEARTBEAT
            if (command == "PING") {

                lastCommandTime = millis();

                webSocket.sendTXT(
                    clientNumber,
                    "PONG"
                );

                return;
            }

            // BRAKE
            if (command == "BRAKE") {

                lastCommandTime = millis();

                stopMotor();

                Serial.println("BRAKE");

                return;
            }

            // THROTTLE
            if (command.startsWith("T:")) {

                String value = command.substring(2);

                if (value.length() == 0) {
                    return;
                }

                for (size_t i = 0; i < value.length(); i++) {

                    if (!isDigit(value[i])) {
                        return;
                    }
                }

                int throttle = value.toInt();

                if (throttle < 0 || throttle > 100) {
                    return;
                }

                lastCommandTime = millis();
                timeoutTriggered = false;

                setThrottle(throttle);

                Serial.printf(
                    "Throttle: %d%%\n",
                    throttle
                );

                return;
            }

            // STEERING
            if (command.startsWith("S:")) {

                String value = command.substring(2);

                if (value.length() == 0) {
                    return;
                }

                int steering = value.toInt();

                if (
                    steering < -540 ||
                    steering > 540
                ) {
                    return;
                }

                lastCommandTime = millis();
                timeoutTriggered = false;

                setSteering(steering);

                Serial.printf(
                    "Steering: %d\n",
                    steering
                );

                return;
            }

            break;
        }

        default:
            break;
    }
}

// =============================================
// SETUP
// =============================================

void setup() {

    Serial.begin(115200);

    delay(300);

    Serial.println();
    Serial.println("==============================");
    Serial.println("KAR MANUAL CONTROLLER");
    Serial.println("==============================");

    // -----------------------------------------
    // MOTOR DRIVER INITIALIZATION
    // -----------------------------------------

    pinMode(MOTOR_SLEEP, OUTPUT);
    pinMode(MOTOR_IN1, OUTPUT);
    pinMode(MOTOR_IN2, OUTPUT);

    // Disable motor driver immediately
    digitalWrite(MOTOR_SLEEP, LOW);

    digitalWrite(MOTOR_IN1, LOW);
    digitalWrite(MOTOR_IN2, LOW);

    stopMotor();

    Serial.println(
        "Motor driver disabled during startup"
    );

    // -----------------------------------------
    // SERVO INITIALIZATION
    // -----------------------------------------

    steeringServo.setPeriodHertz(50);

    steeringServo.attach(
        STEERING_SERVO_PIN,
        500,
        2400
    );

    setSteering(0);

    Serial.println("Steering servo initialized");

    // -----------------------------------------
    // WIFI INITIALIZATION
    // -----------------------------------------

    Serial.println("Connecting to Wi-Fi...");

    WiFi.mode(WIFI_STA);

    WiFi.setAutoReconnect(true);

    WiFi.begin(
        WIFI_SSID,
        WIFI_PASSWORD
    );

    unsigned long wifiStart = millis();

    while (
        WiFi.status() != WL_CONNECTED &&
        millis() - wifiStart < WIFI_TIMEOUT
    ) {

        delay(500);

        Serial.print(".");
    }

    if (WiFi.status() != WL_CONNECTED) {

        Serial.println();
        Serial.println("Wi-Fi connection failed!");

        stopMotor();

        return;
    }

    Serial.println();
    Serial.println("Wi-Fi connected!");

    wifiWasConnected = true;

    Serial.print("ESP32 IP Address: ");
    Serial.println(WiFi.localIP());

    // -----------------------------------------
    // UDP DISCOVERY INITIALIZATION
    // -----------------------------------------

    if (discoveryUDP.begin(DISCOVERY_PORT)) {

        Serial.println(
            "UDP discovery started on port 4210"
        );

    } else {

        Serial.println(
            "UDP discovery initialization failed"
        );
    }

    // -----------------------------------------
    // WEBSOCKET INITIALIZATION
    // -----------------------------------------

    webSocket.begin();

    webSocket.onEvent(webSocketEvent);

    Serial.println(
        "WebSocket server started on port 81"
    );

    // -----------------------------------------
    // FINAL SAFE STATE
    // -----------------------------------------

    stopMotor();

    lastCommandTime = millis();

    Serial.println(
        "System ready - motor stopped"
    );

    Serial.println("==============================");
}

// =============================================
// MAIN LOOP
// =============================================

void loop() {

    // -----------------------------------------
    // WEBSOCKET PROCESSING
    // -----------------------------------------

    webSocket.loop();

    // -----------------------------------------
    // UDP DISCOVERY PROCESSING
    // -----------------------------------------

    if (WiFi.status() == WL_CONNECTED) {

        handleDiscovery();
    }

    // -----------------------------------------
    // COMMAND TIMEOUT PROTECTION
    // -----------------------------------------

    if (
        clientConnected &&
        millis() - lastCommandTime > COMMAND_TIMEOUT
    ) {

        stopMotor();

        setSteering(0);

        if (!timeoutTriggered) {

            Serial.println(
                "Command timeout - SAFE STOP"
            );

            timeoutTriggered = true;
        }
    }

    // -----------------------------------------
    // WIFI LOSS PROTECTION
    // -----------------------------------------

    if (WiFi.status() != WL_CONNECTED) {

        stopMotor();

        setSteering(0);

        clientConnected = false;

        wifiWasConnected = false;

    } else if (!wifiWasConnected) {

        wifiWasConnected = true;

        Serial.println("Wi-Fi reconnected");
    }
}
