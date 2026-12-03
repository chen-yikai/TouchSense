#include "thermal.h"
#include <Wire.h>
#include <Adafruit_MLX90640.h>
#include "config.h"
#include "alerts.h"

static Adafruit_MLX90640 mlx;
static SemaphoreHandle_t frameMutex;
static int16_t sharedFrame[FRAME_N];
static SideStats sharedStats[2];
static volatile uint32_t frameSeq = 0;
static volatile bool sensorOk = false;

#if SIMULATE_SENSOR
// A warm blob that drifts left and right and slowly heats up / cools down.
static int simFrame(float* f) {
  float t = millis() / 1000.0f;
  float cx = 16 + 13 * sinf(t * 0.4f), cy = 12 + 4 * sinf(t * 0.7f);
  float peak = 45 + 50 * (0.5f + 0.5f * sinf(t * 0.15f));
  for (int y = 0; y < FRAME_H; y++)
    for (int x = 0; x < FRAME_W; x++) {
      float d2 = (x - cx) * (x - cx) + (y - cy) * (y - cy);
      f[y * FRAME_W + x] = 24 + (peak - 24) * expf(-d2 / 18.0f) + (random(100) - 50) / 200.0f;
    }
  vTaskDelay(pdMS_TO_TICKS(62));   // ~16 Hz
  return 0;
}
#endif

static void sensorTask(void*) {
  static float frame[FRAME_N];
  static int16_t local[FRAME_N];
  SideStats stats[2] = {};
  uint32_t count = 0, errors = 0, t0 = millis(), lastGood = millis();
  int warmup = SENSOR_WARMUP_FRAMES;

  for (;;) {
#if SIMULATE_SENSOR
    int rc = simFrame(frame);
#else
    int rc = mlx.getFrame(frame);
#endif
    if (rc == 0) {
      lastGood = millis();
      // Out-of-range readings are glitches, not real temperatures.
      for (int i = 0; i < FRAME_N; i++)
        if (frame[i] < SENSOR_MIN_C || frame[i] > SENSOR_MAX_C) frame[i] = NAN;
      // The first frames after power-up are only half-updated (chess mode): skip them.
      if (warmup > 0) {
        warmup--;
        vTaskDelay(1);
        continue;
      }
      hapticsUpdate(frame, stats);
      alertsProcess(frame, stats);
      for (int i = 0; i < FRAME_N; i++) local[i] = isnan(frame[i]) ? local[i] : (int16_t)(frame[i] * 100.0f);
      xSemaphoreTake(frameMutex, portMAX_DELAY);
      memcpy(sharedFrame, local, sizeof(local));
      sharedStats[0] = stats[0];
      sharedStats[1] = stats[1];
      frameSeq++;
      xSemaphoreGive(frameMutex);
      count++;
    } else {
      errors++;
      if (millis() - lastGood > MOTOR_TIMEOUT_MS) motorsOff();   // fail-safe: don't stay stuck buzzing
      vTaskDelay(pdMS_TO_TICKS(5));
    }

    uint32_t now = millis();
    if (now - t0 >= 10000) {
      Serial.printf("Sensor: %.1f FPS, %lu errors\n", count * 1000.0f / (now - t0), (unsigned long)errors);
      count = 0; errors = 0; t0 = now;
    }
    vTaskDelay(1);   // let the idle task run (watchdog)
  }
}

#if !SIMULATE_SENSOR
// Lists every device that answers on the bus — tells a wiring fault from a wrong address.
static void i2cScan() {
  Serial.printf("I2C scan on SDA=%d SCL=%d:\n", I2C_SDA, I2C_SCL);
  Wire.setClock(100000);   // slow and forgiving for the scan
  int found = 0;
  for (uint8_t a = 1; a < 127; a++) {
    Wire.beginTransmission(a);
    if (Wire.endTransmission() == 0) {
      Serial.printf("  found device at 0x%02X%s\n", a, a == MLX90640_I2CADDR_DEFAULT ? " (MLX90640)" : "");
      found++;
    }
  }
  if (!found) Serial.println("  nothing answered: check 3V3/GND, SDA/SCL not swapped, wires seated");
  Wire.setClock(I2C_FREQ);
}
#endif

bool thermalBegin() {
  frameMutex = xSemaphoreCreateMutex();
  sharedStats[0] = sharedStats[1] = SideStats{0, 0, -273.0f};
#if SIMULATE_SENSOR
  Serial.println("MLX90640: SIMULATED frames");
  sensorOk = true;
#else
  Wire.begin(I2C_SDA, I2C_SCL);
  Wire.setClock(I2C_FREQ);
  if (!mlx.begin(MLX90640_I2CADDR_DEFAULT, &Wire)) {
    Serial.println("MLX90640 not found! Check wiring (SDA/SCL/3V3/GND). BLE keeps running.");
    i2cScan();
    return false;
  }
  mlx.setMode(MLX90640_CHESS);
  mlx.setResolution(MLX90640_ADC_18BIT);
  mlx.setRefreshRate(SENSOR_RATE);
  Serial.println("MLX90640 ready");
  sensorOk = true;
#endif
  xTaskCreatePinnedToCore(sensorTask, "mlx", 8192, nullptr, 2, nullptr, 0);
  return true;
}

bool thermalSensorOk() { return sensorOk; }

SideStats thermalSideStats(int side) {
  SideStats s;
  xSemaphoreTake(frameMutex, portMAX_DELAY);
  s = sharedStats[side & 1];
  xSemaphoreGive(frameMutex);
  return s;
}

uint32_t thermalCopyFrame(int16_t out[FRAME_N]) {
  xSemaphoreTake(frameMutex, portMAX_DELAY);
  memcpy(out, sharedFrame, sizeof(sharedFrame));
  uint32_t seq = frameSeq;
  xSemaphoreGive(frameMutex);
  return seq;
}
