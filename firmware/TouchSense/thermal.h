#pragma once
// MLX90640 reader task (core 0): reads frames, drives the haptics and alerts,
// and publishes the latest frame + per-side stats for BLE / Wi-Fi.
#include <Arduino.h>
#include "haptics.h"

bool thermalBegin();                       // false if the camera was not found
bool thermalSensorOk();
SideStats thermalSideStats(int side);      // latest stats, 0 = left, 1 = right
uint32_t thermalCopyFrame(int16_t out[FRAME_N]);   // °C x100, returns frame sequence number
