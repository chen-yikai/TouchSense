#pragma once
// BLE wire format — keep in sync with docs/protocol.md and
// app/src/main/java/edu/saihs/touchsense/ble/BleProtocol.kt
#include <stdint.h>

#define PROTOCOL_VERSION 2

#define UUID_SERVICE "6e7a0001-5c3b-4d9e-8f2a-1b7c0d9e4a10"
#define UUID_STATUS  "6e7a0002-5c3b-4d9e-8f2a-1b7c0d9e4a10"
#define UUID_ALERT   "6e7a0003-5c3b-4d9e-8f2a-1b7c0d9e4a10"
#define UUID_CONTROL "6e7a0004-5c3b-4d9e-8f2a-1b7c0d9e4a10"
#define UUID_INFO    "6e7a0005-5c3b-4d9e-8f2a-1b7c0d9e4a10"

// status.flags
#define STATUS_FLAG_NO_BATTERY  0x01
#define STATUS_FLAG_CHARGING    0x02
#define STATUS_FLAG_SENSOR_OK   0x04
#define STATUS_FLAG_TIME_SYNCED 0x08

enum WifiState : uint8_t { WIFI_NOT_SET_UP = 0, WIFI_CREDS_SAVED = 1, WIFI_CONNECTING = 2, WIFI_CONNECTED = 3 };
enum Severity : uint8_t { SEV_CAUTION = 0, SEV_WARNING = 1, SEV_CRITICAL = 2, SEV_NONE = 0xFF };

#define SIDE_LEFT  0x01
#define SIDE_RIGHT 0x02

enum ControlOp : uint8_t {
  OP_SET_TRIGGER = 0x01,
  OP_SET_MOTOR   = 0x02,
  OP_SET_WIFI    = 0x03,
  OP_SELF_TEST   = 0x04,
  OP_TIME_SYNC   = 0x05,
  OP_CLEAR_WIFI  = 0x06,
  OP_SET_LEVELS  = 0x07,   // i16 caution, i16 warning, i16 critical (°C x100)
};

#pragma pack(push, 1)
struct StatusPacket {          // 21 bytes
  uint8_t version;
  uint8_t battery;             // 0-100, 0xFF unknown
  uint8_t flags;
  uint8_t wifiState;
  uint8_t dutyL, dutyR;
  int16_t peakL, peakR;        // °C x100
  int16_t trigger;             // °C x100
  uint8_t enabledBits;
  uint16_t hotL, hotR;
  int16_t warning;             // °C x100, alert level 1
  int16_t critical;            // °C x100, alert level 2
};

struct AlertPacket {           // 20 bytes
  uint8_t version;
  uint8_t severity;
  uint8_t side;
  uint8_t reserved0;
  uint32_t alertId;
  int16_t maxTemp;             // °C x100
  uint16_t reserved1;
  uint32_t epochSec;           // 0 if clock not synced
  uint32_t uptimeMs;
};
#pragma pack(pop)

static_assert(sizeof(StatusPacket) == 21, "status packet size");
static_assert(sizeof(AlertPacket) == 20, "alert packet size");
