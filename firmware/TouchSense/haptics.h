#pragma once
// Left/right vibration motors driven from the two halves of the thermal image.
#include <Arduino.h>

#define FRAME_W 32
#define FRAME_H 24
#define FRAME_N (FRAME_W * FRAME_H)

struct SideStats {
  uint8_t duty;      // motor PWM 0-255
  uint16_t hot;      // pixels above the trigger (with hysteresis)
  float peak;        // hottest pixel in this half, °C
};

void motorsBegin();
void motorsOff();
uint8_t motorLevel(int side);
void motorsStartSelfTest();   // non-blocking: buzz left, then right

// Called once per sensor frame. Fills stats[0] (left) and stats[1] (right).
void hapticsUpdate(const float* frame, SideStats stats[2]);
