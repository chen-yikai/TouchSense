#include "alerts.h"
#include "config.h"
#include "settings.h"

struct Snapshot {
  uint32_t id;
  int16_t frame[FRAME_N];
};

static QueueHandle_t alertQueue;
static Snapshot snapshots[ALERT_SNAPSHOTS];
static SemaphoreHandle_t snapMutex;
static uint32_t nextId = 1;
static volatile int64_t epochOffsetMs = 0;   // epoch ms - millis()
static volatile bool synced = false;

void clockSync(uint32_t epochSec) {
  epochOffsetMs = (int64_t)epochSec * 1000 - (int64_t)millis();
  synced = true;
  Serial.printf("Clock synced: %lu\n", (unsigned long)epochSec);
}
bool clockSynced() { return synced; }
uint32_t clockEpoch() { return synced ? (uint32_t)((millis() + epochOffsetMs) / 1000) : 0; }

void alertsBegin() {
  alertQueue = xQueueCreate(8, sizeof(AlertPacket));
  snapMutex = xSemaphoreCreateMutex();
  memset(snapshots, 0, sizeof(snapshots));
}

static uint8_t classify(float peak) {
  if (peak >= settingsCritical()) return SEV_CRITICAL;
  if (peak >= settingsWarning()) return SEV_WARNING;
  return SEV_CAUTION;
}

void alertsProcess(const float* frame, const SideStats stats[2]) {
  static uint8_t episodeMax[2] = {SEV_NONE, SEV_NONE};   // highest severity reported this episode
  static uint32_t lastHotMs[2] = {0, 0};
  const uint32_t now = millis();

  uint8_t side = 0, severity = SEV_NONE;
  float maxTemp = -273;
  for (int s = 0; s < 2; s++) {
    if (stats[s].hot == 0) {
      if (episodeMax[s] != SEV_NONE && now - lastHotMs[s] > ALERT_EPISODE_END_MS) episodeMax[s] = SEV_NONE;
      continue;
    }
    lastHotMs[s] = now;
    uint8_t sev = classify(stats[s].peak);
    if (episodeMax[s] == SEV_NONE || sev > episodeMax[s]) {
      episodeMax[s] = sev;
      side |= (s == 0) ? SIDE_LEFT : SIDE_RIGHT;
      if (severity == SEV_NONE || sev > severity) severity = sev;
      if (stats[s].peak > maxTemp) maxTemp = stats[s].peak;
    }
  }
  if (!side) return;

  AlertPacket a = {};
  a.version = PROTOCOL_VERSION;
  a.severity = severity;
  a.side = side;
  a.alertId = nextId++;
  a.maxTemp = (int16_t)(maxTemp * 100.0f);
  a.epochSec = clockEpoch();
  a.uptimeMs = now;

  xSemaphoreTake(snapMutex, portMAX_DELAY);
  Snapshot& slot = snapshots[a.alertId % ALERT_SNAPSHOTS];
  slot.id = a.alertId;
  float fill = 1e9f;   // invalid pixels take the coldest valid value so they don't skew the color scale
  for (int i = 0; i < FRAME_N; i++) if (!isnan(frame[i]) && frame[i] < fill) fill = frame[i];
  if (fill > 1e8f) fill = 0;
  for (int i = 0; i < FRAME_N; i++) slot.frame[i] = (int16_t)((isnan(frame[i]) ? fill : frame[i]) * 100.0f);
  xSemaphoreGive(snapMutex);

  if (xQueueSend(alertQueue, &a, 0) != pdTRUE) Serial.println("Alert queue full, dropped");
  static const char* names[] = {"CAUTION", "WARNING", "CRITICAL"};
  Serial.printf("Alert #%lu %s side=%u max=%.1f C\n", (unsigned long)a.alertId, names[severity], side, maxTemp);
}

bool alertsPop(AlertPacket& out) {
  return xQueueReceive(alertQueue, &out, 0) == pdTRUE;
}

bool alertsSnapshot(uint32_t id, int16_t out[FRAME_N]) {
  bool ok = false;
  xSemaphoreTake(snapMutex, portMAX_DELAY);
  const Snapshot& slot = snapshots[id % ALERT_SNAPSHOTS];
  if (id != 0 && slot.id == id) {
    memcpy(out, slot.frame, sizeof(slot.frame));
    ok = true;
  }
  xSemaphoreGive(snapMutex);
  return ok;
}
