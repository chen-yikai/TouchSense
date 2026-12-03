#include "haptics.h"
#include "config.h"
#include "settings.h"

static const uint8_t motorPins[2] = {MOTOR_L_PIN, MOTOR_R_PIN};
static volatile uint8_t motorDuty[2] = {0, 0};
static volatile bool selfTestRunning = false;

static void motorWrite(int side, uint8_t duty) {
  ledcWrite(motorPins[side], duty);
  motorDuty[side] = duty;
}

void motorsBegin() {
  for (int s = 0; s < 2; s++) ledcAttach(motorPins[s], MOTOR_PWM_FREQ, 8);
  motorsOff();
}

void motorsOff() {
  motorWrite(0, 0);
  motorWrite(1, 0);
}

uint8_t motorLevel(int side) { return motorDuty[side & 1]; }

static void selfTestTask(void*) {
  const char* names[2] = {"left", "right"};
  motorsOff();
  for (int s = 0; s < 2; s++) {
    Serial.printf("Motor test: %s\n", names[s]);
    motorWrite(s, 255);
    vTaskDelay(pdMS_TO_TICKS(400));
    motorWrite(s, 0);
    vTaskDelay(pdMS_TO_TICKS(1000));   // 1 s gap so left and right are easy to tell apart
  }
  selfTestRunning = false;
  vTaskDelete(nullptr);
}

void motorsStartSelfTest() {
  if (selfTestRunning) return;
  selfTestRunning = true;
  xTaskCreate(selfTestTask, "motorTest", 2048, nullptr, 1, nullptr);
}

// Split the frame down the middle; vibrate the side that sees something hotter
// than the trigger, stronger the closer the hot object appears. The camera can't
// measure range, so closeness comes from apparent size (area ~ 1/d^2) and how
// far the peak is above the trigger (far objects get averaged with background).
void hapticsUpdate(const float* frame, SideStats stats[2]) {
  static bool active[2] = {false, false};
  static float level[2] = {0, 0};
  const float trigger = settingsTrigger(), release = trigger - HOT_HYSTERESIS_C;
  int hot[2] = {0, 0};
  float peak[2] = {-273, -273};

  for (int y = 0; y < FRAME_H; y++) {
    for (int x = 0; x < FRAME_W; x++) {
      float t = frame[y * FRAME_W + x];
      if (isnan(t)) continue;
      bool rawLeft = x < FRAME_W / 2;
      int side = (rawLeft != MIRROR_VIEW) ? 0 : 1;   // with mirroring, raw left = wearer's right
      if (t > peak[side]) peak[side] = t;
      if (t > (active[side] ? release : trigger)) hot[side]++;
    }
  }

  for (int s = 0; s < 2; s++) {
    active[s] = hot[s] > 0;
    stats[s].hot = hot[s];
    stats[s].peak = peak[s];
    if (selfTestRunning) { stats[s].duty = motorDuty[s]; continue; }
    if (!active[s] || !settingsMotorEnabled(s)) {   // disabled motors still report hot pixels
      level[s] = 0;
      motorWrite(s, 0);
    } else {
      float bySize = sqrtf((float)hot[s] / NEAR_PIXELS);
      float byTemp = (peak[s] - trigger) / NEAR_TEMP_SPAN_C;
      float closeness = constrain(max(bySize, byTemp), 0.0f, 1.0f);
      float target = MOTOR_MIN_DUTY + (255 - MOTOR_MIN_DUTY) * closeness;
      level[s] = level[s] == 0 ? target : level[s] * 0.5f + target * 0.5f;   // light smoothing
      motorWrite(s, (uint8_t)level[s]);
    }
    stats[s].duty = motorDuty[s];
  }
}
