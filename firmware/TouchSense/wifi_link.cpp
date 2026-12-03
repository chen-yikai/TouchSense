#include "wifi_link.h"
#include <WiFi.h>
#include <WebServer.h>
#include "settings.h"
#include "alerts.h"
#include "thermal.h"
#include "config.h"

static WebServer server(80);
static bool haveCreds = false;
static bool serverStarted = false;

static void sendFrame(const int16_t* frame) {
  server.sendHeader("Cache-Control", "no-store");
  server.send_P(200, "application/octet-stream", (const char*)frame, FRAME_N * sizeof(int16_t));
}

static void handleSnapshot() {
  static int16_t buf[FRAME_N];
  uint32_t id = server.arg("id").toInt();
  if (id == 0 || !alertsSnapshot(id, buf)) {
    server.send(404, "text/plain", "no snapshot");
    return;
  }
  sendFrame(buf);
}

static void handleFrame() {
  static int16_t buf[FRAME_N];
  thermalCopyFrame(buf);
  sendFrame(buf);
}

static void handleInfo() {
  server.send(200, "text/plain", "fw=" FW_VERSION ";w=32;h=24;sensor=MLX90640");
}

static void connectStation() {
  String ssid, pass;
  haveCreds = settingsWifi(ssid, pass);
  WiFi.disconnect(true);
  if (!haveCreds) {
    WiFi.mode(WIFI_OFF);
    return;
  }
  WiFi.mode(WIFI_STA);
  WiFi.setSleep(false);            // power save adds big latency spikes
  WiFi.setAutoReconnect(true);
  WiFi.begin(ssid.c_str(), pass.c_str());
  Serial.printf("Wi-Fi: joining \"%s\"\n", ssid.c_str());
}

void wifiBegin() {
  server.on("/snapshot", handleSnapshot);
  server.on("/frame", handleFrame);
  server.on("/info", handleInfo);
  connectStation();
}

void wifiLoop() {
  static wl_status_t last = WL_IDLE_STATUS;
  wl_status_t st = WiFi.status();
  if (st != last) {
    last = st;
    if (st == WL_CONNECTED) {
      Serial.printf("Wi-Fi: connected, http://%s/\n", WiFi.localIP().toString().c_str());
      if (!serverStarted) { server.begin(); serverStarted = true; }
    }
  }
  if (serverStarted && st == WL_CONNECTED) server.handleClient();
}

WifiState wifiState() {
  if (!haveCreds) return WIFI_NOT_SET_UP;
  return WiFi.status() == WL_CONNECTED ? WIFI_CONNECTED : WIFI_CONNECTING;
}

String wifiIp() { return WiFi.status() == WL_CONNECTED ? WiFi.localIP().toString() : String(); }

void wifiSetCredentials(const String& ssid, const String& pass) {
  settingsSetWifi(ssid, pass);
  connectStation();
}

void wifiClearCredentials() {
  settingsClearWifi();
  connectStation();
  Serial.println("Wi-Fi: credentials cleared");
}
