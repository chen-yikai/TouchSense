#include "status_led.h"
#include "config.h"

static void ledSet(bool on, bool connected) {
#if STATUS_LED_RGB
  const uint8_t b = STATUS_LED_BRIGHTNESS;
  if (!on) rgbLedWrite(STATUS_LED_PIN, 0, 0, 0);
  else if (connected) rgbLedWrite(STATUS_LED_PIN, 0, b, 0);   // green: connected
  else rgbLedWrite(STATUS_LED_PIN, 0, 0, b);                  // blue: advertising
#else
  digitalWrite(STATUS_LED_PIN, on ? HIGH : LOW);
#endif
}

void statusLedBegin() {
#if !STATUS_LED_RGB
  pinMode(STATUS_LED_PIN, OUTPUT);
#endif
  ledSet(false, false);
}

void statusLedUpdate(bool connected) {
  static int8_t lastState = -1;   // 0 = blink off, 1 = blink on, 2 = solid
  static uint32_t lastToggle = 0;
  int8_t state;
  if (connected) {
    state = 2;
  } else {
    if (lastState == 2 || millis() - lastToggle >= STATUS_LED_BLINK_MS) {
      state = (lastState == 1) ? 0 : 1;
      lastToggle = millis();
    } else {
      state = lastState;
    }
  }
  if (state == lastState) return;   // only touch the LED when something changes
  lastState = state;
  ledSet(state != 0, connected);
}
