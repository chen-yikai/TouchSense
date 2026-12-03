#include "battery.h"
#include "config.h"

void batteryBegin() {
#if BATTERY_PRESENT
  analogReadResolution(12);
  pinMode(BATTERY_ADC_PIN, INPUT);
#endif
}

uint8_t batteryPercent() {
#if BATTERY_PRESENT
  // 1:2 divider on a single-cell LiPo: 3.3 V = 0 %, 4.2 V = 100 % (rough linear estimate).
  float v = analogReadMilliVolts(BATTERY_ADC_PIN) * 2.0f / 1000.0f;
  return (uint8_t)constrain((v - 3.3f) / (4.2f - 3.3f) * 100.0f, 0.0f, 100.0f);
#else
  return 0xFF;
#endif
}

bool batteryPresent() { return BATTERY_PRESENT; }
bool batteryCharging() { return false; }
