#include "ble_service.h"
#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLEUtils.h>
#include <esp_mac.h>
#if defined(CONFIG_BLUEDROID_ENABLED)
#include <BLE2902.h>
#endif
#include "config.h"
#include "protocol.h"
#include "alerts.h"
#include "battery.h"
#include "haptics.h"
#include "settings.h"
#include "thermal.h"
#include "wifi_link.h"

static BLEServer* server;
static BLECharacteristic* statusChar;
static BLECharacteristic* alertChar;
static BLECharacteristic* controlChar;
static BLECharacteristic* infoChar;
static volatile bool connected = false;
static volatile bool statusDirty = true;   // send a status right away (connect, setting changed)

// info: "fw=..;proto=..;w=32;h=24;sensor=MLX90640;ip=<a.b.c.d or empty>;ssid=<saved hotspot name>"
// ssid is last so the name may contain any character. The password is never exposed.
static void refreshInfo() {
  String ssid, pass;
  settingsWifi(ssid, pass);
  String info = "fw=" FW_VERSION ";proto=" + String(PROTOCOL_VERSION) + ";w=32;h=24;sensor=MLX90640;ip=" + wifiIp() + ";ssid=" + ssid;
  infoChar->setValue(info);
}

static int16_t toCenti(float c) { return (int16_t)constrain(c * 100.0f, -32768.0f, 32767.0f); }

static StatusPacket buildStatus() {
  StatusPacket p = {};
  SideStats l = thermalSideStats(0), r = thermalSideStats(1);
  p.version = PROTOCOL_VERSION;
  p.battery = batteryPercent();
  p.flags = (batteryPresent() ? 0 : STATUS_FLAG_NO_BATTERY) | (batteryCharging() ? STATUS_FLAG_CHARGING : 0) |
            (thermalSensorOk() ? STATUS_FLAG_SENSOR_OK : 0) | (clockSynced() ? STATUS_FLAG_TIME_SYNCED : 0);
  p.wifiState = wifiState();
  p.dutyL = motorLevel(0);
  p.dutyR = motorLevel(1);
  p.peakL = toCenti(l.peak);
  p.peakR = toCenti(r.peak);
  p.trigger = toCenti(settingsTrigger());
  p.enabledBits = (settingsMotorEnabled(0) ? 1 : 0) | (settingsMotorEnabled(1) ? 2 : 0);
  p.hotL = l.hot;
  p.hotR = r.hot;
  p.warning = toCenti(settingsWarning());
  p.critical = toCenti(settingsCritical());
  return p;
}

class ServerCallbacks : public BLEServerCallbacks {
  void onConnect(BLEServer*) override {
    connected = true;
    statusDirty = true;
    Serial.println("BLE: phone connected");
  }
  void onDisconnect(BLEServer*) override {
    connected = false;
    Serial.println("BLE: phone disconnected, advertising again");
    BLEDevice::startAdvertising();
  }
};

// Handles writes to the control characteristic: opcode byte + arguments.
class ControlCallbacks : public BLECharacteristicCallbacks {
  void onWrite(BLECharacteristic* c) override {
    const uint8_t* d = c->getData();
    size_t n = c->getLength();
    if (n < 1) return;
    switch (d[0]) {
      case OP_SET_TRIGGER:
        if (n >= 3) settingsSetTrigger((int16_t)(d[1] | (d[2] << 8)) / 100.0f);
        break;
      case OP_SET_MOTOR:
        if (n >= 3 && d[1] <= 1) settingsSetMotorEnabled(d[1], d[2] != 0);
        break;
      case OP_SET_WIFI: {
        // u8 ssidLen, ssid, u8 passLen, pass
        if (n < 2) break;
        size_t sl = d[1];
        if (sl == 0 || sl > 32 || n < 3 + sl) break;
        size_t pl = d[2 + sl];
        if (pl > 63 || n < 3 + sl + pl) break;
        String ssid, pass;
        ssid.concat((const char*)d + 2, sl);
        pass.concat((const char*)d + 3 + sl, pl);
        wifiSetCredentials(ssid, pass);
        refreshInfo();
        break;
      }
      case OP_SELF_TEST:
        motorsStartSelfTest();
        break;
      case OP_TIME_SYNC:
        if (n >= 5) clockSync((uint32_t)d[1] | ((uint32_t)d[2] << 8) | ((uint32_t)d[3] << 16) | ((uint32_t)d[4] << 24));
        break;
      case OP_SET_LEVELS:
        if (n >= 7) {
          auto i16 = [&](int o) { return (int16_t)(d[o] | (d[o + 1] << 8)) / 100.0f; };
          settingsSetLevels(i16(1), i16(3), i16(5));
        }
        break;
      case OP_CLEAR_WIFI:
        wifiClearCredentials();
        refreshInfo();
        break;
      default:
        Serial.printf("BLE: unknown opcode 0x%02x\n", d[0]);
        return;
    }
    statusDirty = true;
  }
};

static BLECharacteristic* addChar(BLEService* svc, const char* uuid, uint32_t props) {
  BLECharacteristic* c = svc->createCharacteristic(uuid, props);
#if defined(CONFIG_BLUEDROID_ENABLED)
  if (props & BLECharacteristic::PROPERTY_NOTIFY) c->addDescriptor(new BLE2902());
#endif
  return c;
}

void bleBegin() {
  uint8_t mac[6];
  esp_read_mac(mac, ESP_MAC_BT);
  char name[24];
  snprintf(name, sizeof(name), BLE_NAME_PREFIX "%02X%02X", mac[4], mac[5]);

  BLEDevice::init(name);
  BLEDevice::setMTU(BLE_MTU);
  server = BLEDevice::createServer();
  server->setCallbacks(new ServerCallbacks());

  BLEService* svc = server->createService(UUID_SERVICE);
  statusChar = addChar(svc, UUID_STATUS, BLECharacteristic::PROPERTY_READ | BLECharacteristic::PROPERTY_NOTIFY);
  alertChar = addChar(svc, UUID_ALERT, BLECharacteristic::PROPERTY_READ | BLECharacteristic::PROPERTY_NOTIFY);
  controlChar = addChar(svc, UUID_CONTROL, BLECharacteristic::PROPERTY_WRITE);
  infoChar = addChar(svc, UUID_INFO, BLECharacteristic::PROPERTY_READ);
  controlChar->setCallbacks(new ControlCallbacks());

  StatusPacket st = buildStatus();
  statusChar->setValue((uint8_t*)&st, sizeof(st));
  AlertPacket none = {};
  none.version = PROTOCOL_VERSION;
  none.severity = SEV_NONE;
  alertChar->setValue((uint8_t*)&none, sizeof(none));
  refreshInfo();
  svc->start();

  BLEAdvertising* adv = BLEDevice::getAdvertising();
  adv->addServiceUUID(UUID_SERVICE);
  adv->setScanResponse(true);   // name goes in the scan response (128-bit UUID fills the adv packet)
  BLEDevice::startAdvertising();
  Serial.printf("BLE advertising as %s\n", name);
}

bool bleConnected() { return connected; }

void bleLoop() {
  static uint32_t lastStatus = 0;
  static uint8_t lastDuty[2] = {0, 0};
  if (!connected) return;

  // Wi-Fi joined/lost: refresh info (IP) and tell the app right away.
  static WifiState lastWifi = WIFI_NOT_SET_UP;
  WifiState w = wifiState();
  if (w != lastWifi) {
    lastWifi = w;
    refreshInfo();
    statusDirty = true;
  }

  AlertPacket a;
  while (alertsPop(a)) {
    alertChar->setValue((uint8_t*)&a, sizeof(a));
    alertChar->notify();
    statusDirty = true;
  }

  // Motors switching on/off is worth an immediate update; otherwise 2 Hz.
  bool motorsChanged = (motorLevel(0) > 0) != (lastDuty[0] > 0) || (motorLevel(1) > 0) != (lastDuty[1] > 0);
  uint32_t now = millis();
  if ((statusDirty || motorsChanged) ? now - lastStatus >= 100 : now - lastStatus >= BLE_STATUS_INTERVAL_MS) {
    StatusPacket st = buildStatus();
    statusChar->setValue((uint8_t*)&st, sizeof(st));
    statusChar->notify();
    lastStatus = now;
    lastDuty[0] = st.dutyL;
    lastDuty[1] = st.dutyR;
    statusDirty = false;
  }
}
