#pragma once
// Battery level. No battery hardware yet: reports "unknown" with the no-battery flag.
#include <Arduino.h>

void batteryBegin();
uint8_t batteryPercent();   // 0-100, 0xFF = unknown
bool batteryPresent();
bool batteryCharging();
