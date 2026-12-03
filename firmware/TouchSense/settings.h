#pragma once
// Persistent settings in NVS (namespace "haptics", same keys as the original web sketch).
#include <Arduino.h>

void settingsBegin();

float settingsTrigger();                 // °C
void settingsSetTrigger(float c);        // clamped to HOT_C_MIN..HOT_C_MAX, saved

// Alert levels (°C). Caution is the trigger. Setting them keeps caution < warning < critical.
float settingsWarning();
float settingsCritical();
void settingsSetLevels(float caution, float warning, float critical);

bool settingsMotorEnabled(int side);     // 0 = left, 1 = right
void settingsSetMotorEnabled(int side, bool en);

bool settingsWifi(String& ssid, String& pass);   // false if none saved
void settingsSetWifi(const String& ssid, const String& pass);
void settingsClearWifi();
