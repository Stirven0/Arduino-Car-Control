package com.aa.arduinocarcontrol.network;

import android.content.Context;
import android.content.SharedPreferences;

public class AppPrefs {
    private static final String PREFS_NAME = "arduino_car_prefs";
    private static final String KEY_MODE = "app_mode";
    private static final String KEY_TARGET_IP = "target_ip";

    public static final String MODE_CONTROL = "control";
    public static final String MODE_RECEIVER = "receptor";

    private final SharedPreferences prefs;

    public AppPrefs(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public String getMode() {
        return prefs.getString(KEY_MODE, MODE_CONTROL);
    }

    public boolean isControlMode() {
        return MODE_CONTROL.equals(getMode());
    }

    public boolean isReceiverMode() {
        return MODE_RECEIVER.equals(getMode());
    }

    public void setMode(String mode) {
        prefs.edit().putString(KEY_MODE, mode).apply();
    }

    public String getTargetIp() {
        return prefs.getString(KEY_TARGET_IP, "");
    }

    public void setTargetIp(String ip) {
        prefs.edit().putString(KEY_TARGET_IP, ip).apply();
    }
}
