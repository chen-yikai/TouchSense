#include "settings.h"
#include <Preferences.h>
#include "config.h"

static Preferences prefs;
static volatile float hotC = HOT_C_DEFAULT;
static volatile float warnC = WARNING_C_DEFAULT;
static volatile float critC = CRITICAL_C_DEFAULT;

// Keep caution < warning < critical (at least 1 °C apart) and inside the allowed ranges.
static void orderLevels(float& c, float& w, float& cr) {
  c = constrain(c, HOT_C_MIN, HOT_C_MAX);
  w = constrain(w, c + 1.0f, LEVEL_C_MAX - 1.0f);
  cr = constrain(cr, w + 1.0f, LEVEL_C_MAX);
}
static volatile bool motorEnabled[2] = {true, true};

void settingsBegin() {
  prefs.begin("haptics", false);
  hotC = constrain(prefs.getFloat("hotC", HOT_C_DEFAULT), HOT_C_MIN, HOT_C_MAX);
  float c = hotC, w = prefs.getFloat("warnC", WARNING_C_DEFAULT), cr = prefs.getFloat("critC", CRITICAL_C_DEFAULT);
  orderLevels(c, w, cr);
  warnC = w;
  critC = cr;
  motorEnabled[0] = prefs.getBool("enL", true);
  motorEnabled[1] = prefs.getBool("enR", true);
  Serial.printf("Settings: caution %.1f / warning %.1f / critical %.1f C\n", hotC, warnC, critC);
  Serial.printf("Settings: trigger %.1f C, motors L=%s R=%s\n", hotC,
                motorEnabled[0] ? "on" : "off", motorEnabled[1] ? "on" : "off");
}

float settingsTrigger() { return hotC; }

void settingsSetTrigger(float c) {
  if (isnan(c)) return;
  settingsSetLevels(c, warnC, critC);
}

float settingsWarning() { return warnC; }
float settingsCritical() { return critC; }

void settingsSetLevels(float c, float w, float cr) {
  if (isnan(c) || isnan(w) || isnan(cr)) return;
  orderLevels(c, w, cr);
  if (c != hotC) { hotC = c; prefs.putFloat("hotC", c); }
  if (w != warnC) { warnC = w; prefs.putFloat("warnC", w); }
  if (cr != critC) { critC = cr; prefs.putFloat("critC", cr); }
  Serial.printf("Levels: caution %.1f / warning %.1f / critical %.1f C\n", c, w, cr);
}

bool settingsMotorEnabled(int side) { return motorEnabled[side & 1]; }

void settingsSetMotorEnabled(int side, bool en) {
  side &= 1;
  if (motorEnabled[side] == en) return;
  motorEnabled[side] = en;
  prefs.putBool(side ? "enR" : "enL", en);
  Serial.printf("%s motor %s\n", side ? "Right" : "Left", en ? "enabled" : "disabled");
}

bool settingsWifi(String& ssid, String& pass) {
  ssid = prefs.getString("ssid", "");
  pass = prefs.getString("pass", "");
  return ssid.length() > 0;
}

void settingsSetWifi(const String& ssid, const String& pass) {
  prefs.putString("ssid", ssid);
  prefs.putString("pass", pass);
}

void settingsClearWifi() {
  prefs.remove("ssid");
  prefs.remove("pass");
}
