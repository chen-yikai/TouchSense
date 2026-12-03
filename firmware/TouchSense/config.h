#pragma once
// ============================================================================
//  TouchSense — user configuration. Everything you may want to change is here.
// ============================================================================

#define FW_VERSION "1.0.0"

// ---- MLX90640 thermal camera (I2C) ----
#define I2C_SDA 8
#define I2C_SCL 9
#define I2C_FREQ 1000000               // 1 MHz needed for 16 Hz
#define SENSOR_RATE MLX90640_16_HZ     // try MLX90640_8_HZ if you get read errors
#ifndef SIMULATE_SENSOR
#define SIMULATE_SENSOR 0              // 1 = fake frames (develop the app without a camera)
#endif
#define SENSOR_WARMUP_FRAMES 8         // first frames after power-up are garbage: ignore them
#define SENSOR_MIN_C -40.0f            // MLX90640 rated range; pixels outside are treated as invalid
#define SENSOR_MAX_C 300.0f

// ---- Vibration motors (through a driver, never a bare motor on a GPIO) ----
#define MOTOR_L_PIN 4
#define MOTOR_R_PIN 5
#define MIRROR_VIEW true               // which camera half drives which motor; flip if sides are swapped
#define MOTOR_MIN_DUTY 90              // 0-255, lowest duty that reliably spins your motor
#define MOTOR_PWM_FREQ 20000           // Hz, above hearing range
#define MOTOR_TIMEOUT_MS 500           // stop motors if the sensor stops delivering frames

// ---- Haptic trigger ----
#define HOT_C_DEFAULT 50.0f            // start vibrating above this (changeable from the app)
#define HOT_C_MIN 25.0f
#define HOT_C_MAX 150.0f
#define HOT_HYSTERESIS_C 2.0f          // stop 2 °C below the trigger
#define NEAR_PIXELS 96                 // hot pixels in one half that count as "right in front"
#define NEAR_TEMP_SPAN_C 70.0f         // peak this far above the trigger counts as "right in front"

// ---- Alerts (see docs/protocol.md) ----
// Caution = the haptic trigger above. Warning/critical are absolute temperatures,
// changeable from the app; the device keeps caution < warning < critical.
#define WARNING_C_DEFAULT 70.0f
#define CRITICAL_C_DEFAULT 90.0f
#define LEVEL_C_MAX 250.0f             // highest warning/critical level the app may set
#define ALERT_EPISODE_END_MS 5000      // side must be quiet this long before a new episode
#define ALERT_SNAPSHOTS 8              // frames kept in RAM for the Wi-Fi transfer

// ---- Battery (no hardware yet) ----
#define BATTERY_PRESENT 0              // set to 1 once a battery gauge/divider is wired up
#define BATTERY_ADC_PIN 1

// ---- Onboard status LED ----
// Blinks blue while waiting for the phone, solid green once connected.
// ESP32-S3-DevKitC-1 v1.0: RGB LED on GPIO 48 (RGB_BUILTIN). v1.1 boards use GPIO 38.
// For a plain single-color LED, set STATUS_LED_RGB 0 and STATUS_LED_PIN to its GPIO.
#define STATUS_LED_RGB 1
#ifdef RGB_BUILTIN
#define STATUS_LED_PIN RGB_BUILTIN
#else
#define STATUS_LED_PIN 48
#endif
#define STATUS_LED_BLINK_MS 400        // on/off time while advertising
#define STATUS_LED_BRIGHTNESS 40       // 0-255, RGB LED only

// ---- BLE ----
#define BLE_NAME_PREFIX "TouchSense-"
#define BLE_STATUS_INTERVAL_MS 500     // 2 Hz status notifications
#define BLE_MTU 247
