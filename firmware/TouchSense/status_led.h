#pragma once
// Onboard LED shows the BLE link: blinking = waiting for the phone, solid = connected.
#include <Arduino.h>

void statusLedBegin();
void statusLedUpdate(bool connected);   // call often from loop()
