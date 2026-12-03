#pragma once
// Turns per-side haptic activity into discrete alerts (caution/warning/critical)
// and keeps a snapshot of the frame for each alert (sent over Wi-Fi later).
#include <Arduino.h>
#include "protocol.h"
#include "haptics.h"

void alertsBegin();

// Sensor task: call once per frame.
void alertsProcess(const float* frame, const SideStats stats[2]);

// Main loop: next alert to notify, if any.
bool alertsPop(AlertPacket& out);

// Snapshot of the frame (°C x100) captured when alert `id` fired.
bool alertsSnapshot(uint32_t id, int16_t out[FRAME_N]);

// Wall clock from the phone (TIME_SYNC).
void clockSync(uint32_t epochSec);
bool clockSynced();
uint32_t clockEpoch();   // 0 if not synced
