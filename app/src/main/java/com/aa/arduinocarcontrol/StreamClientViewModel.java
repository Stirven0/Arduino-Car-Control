package com.aa.arduinocarcontrol;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import android.graphics.Bitmap;

import com.aa.arduinocarcontrol.streaming.StreamClient;

public class StreamClientViewModel extends ViewModel {
    private final MutableLiveData<Boolean> isConnected = new MutableLiveData<>(false);
    private StreamClient streamClient;

    public StreamClientViewModel() {
        streamClient = new StreamClient();
        streamClient.setStreamListener(new StreamClient.StreamListener() {
            @Override
            public void onConnectionEstablished() {
                isConnected.postValue(true);
            }

            @Override
            public void onConnectionLost() {
                isConnected.postValue(false);
            }

            @Override
            public void onError(String error) {
                isConnected.postValue(false);
            }

            @Override
            public void onFrameReceived(Bitmap frame) { /* Ignora o maneja */ }
        });
    }

    public void connect(String url) {
        if (!isConnected.getValue()) {
            streamClient.startReceiving(url);
        }
    }

    public void disconnect() {
        if (isConnected.getValue()) {
            streamClient.release();
        }
    }

    public LiveData<Boolean> getIsConnected() {
        return isConnected;
    }
}
