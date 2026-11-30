# K.A.R. – Manual Controller

K.A.R. is a custom-built RC car manual control system that uses an Android application and an ESP32 microcontroller to control a vehicle wirelessly over Wi-Fi.

The project combines a custom Android controller interface with ESP32-based motor and steering control.

## Project Overview

The K.A.R. Manual Controller consists of two main components:

- **Android Application:** Provides the user interface for controlling the RC car.
- **ESP32 Firmware:** Receives control commands over Wi-Fi and operates the motor driver and steering servo.

## Features

- Custom Android controller interface.
- Virtual steering wheel for directional control.
- Adjustable throttle control.
- Wireless communication over Wi-Fi.
- Automatic ESP32 discovery using UDP.
- WebSocket-based real-time command communication.
- Steering servo control.
- DC motor control using the DRV8833 motor driver.
- Connection monitoring and safety-related command handling.

## Hardware Components

| Component | Description |
|---|---|
| Microcontroller | ESP32 WROOM-32 |
| Motor Driver | DRV8833 |
| Drive Motor | DC toy RC car motor |
| Steering | Servo motor |
| Power Supply | 2S battery |
| Controller | Android smartphone |

## Software & Technologies

- Android Studio
- Kotlin
- Jetpack Compose
- Arduino Framework
- ESP32
- Wi-Fi
- WebSocket
- UDP Discovery

## Repository Structure

```text
KAR-Manual-Controller/
│
├── Android-App/
│   └── Android application source code
│
├── ESP32-Firmware/
│   └── ESP32 firmware source code
│
├── README.md
└── .gitignore
```

## Communication Architecture

1. The Android application discovers the ESP32 over the local Wi-Fi network using UDP.
2. The ESP32 responds with its network address and WebSocket port.
3. The Android application establishes a WebSocket connection.
4. Steering and throttle commands are transmitted to the ESP32.
5. The ESP32 processes the commands and controls the motor driver and steering servo.

**Communication details:**
- UDP discovery port: `4210`
- WebSocket port: `81`

## Getting Started

### Android Application

1. Install Android Studio.
2. Open the `Android-App` project.
3. Allow Gradle to synchronize.
4. Connect an Android device.
5. Build and install the application.

### ESP32 Firmware

1. Install Arduino IDE or a compatible ESP32 development environment.
2. Open the firmware project from `ESP32-Firmware`.
3. Configure your Wi-Fi credentials.
4. Verify the ESP32 board and pin configuration.
5. Upload the firmware to the ESP32.

### Connecting the Controller

1. Connect the ESP32 and Android phone to the same Wi-Fi network.
2. Launch the Android application.
3. Allow the application to discover the ESP32.
4. Establish the connection and control the vehicle.

## Safety Notes

- Verify motor voltage and current ratings before operation.
- Check all motor driver and servo connections.
- Test the vehicle with its wheels lifted before driving.
- Keep the vehicle clear of people and obstacles during testing.
- Never publish Wi-Fi passwords, API keys or private credentials.

## Project Status

The K.A.R. Manual Controller is an ongoing development project. Hardware integration, controller responsiveness, communication reliability and firmware improvements are part of its continued development.

## Author

**Anish Kumar**

B.Tech – Electronics and Communication Engineering

---

*Built with curiosity, electronics and code.*
