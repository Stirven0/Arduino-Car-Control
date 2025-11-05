package com.aa.arduinocarcontrol;

import com.aa.crash_handler.CrashHandler;
import android.app.Application;
public class MyApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        CrashHandler.registerGlobal(this);
    }
}



