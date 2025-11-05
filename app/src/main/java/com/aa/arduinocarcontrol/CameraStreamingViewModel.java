package com.aa.arduinocarcontrol;

import android.app.Application;
import android.content.Intent;

import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.aa.arduinocarcontrol.streaming.CameraStreamingService;

public class CameraStreamingViewModel extends AndroidViewModel {
    private final MutableLiveData<Boolean> streaming = new MutableLiveData<>(false);

    public CameraStreamingViewModel(Application app) { super(app); }

    public void start(int port) {
        Intent i = new Intent(getApplication(), CameraStreamingService.class);
        i.putExtra("PORT", port);
        getApplication().startService(i);
        streaming.setValue(true);
    }

    public void stop() {
        getApplication().stopService(
                new Intent(getApplication(), CameraStreamingService.class));
        streaming.setValue(false);
    }

    public LiveData<Boolean> isStreaming() { return streaming; }
}
