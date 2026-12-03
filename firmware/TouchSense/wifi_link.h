#pragma once
// Wi-Fi link to the phone's hotspot for large transfers. The app sends the
// hotspot name/password over BLE; the device joins it as a station and serves:
//   GET /snapshot?id=N  -> alert N's frame, 32x24 int16 LE (°C x100), 1536 bytes
//   GET /frame          -> latest live frame, same format
//   GET /info           -> same text as the BLE info characteristic
#include <Arduino.h>
#include "protocol.h"

void wifiBegin();
void wifiLoop();                 // call from loop(): HTTP server + reconnects
WifiState wifiState();
String wifiIp();                 // "" when not connected
void wifiSetCredentials(const String& ssid, const String& pass);
void wifiClearCredentials();
