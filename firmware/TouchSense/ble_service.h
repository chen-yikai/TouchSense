#pragma once
// TouchSense GATT server (see docs/protocol.md).
#include <Arduino.h>

void bleBegin();
void bleLoop();        // call from loop(): status notifications + queued alerts
bool bleConnected();
