package com.aa.arduinocarcontrol;

import android.graphics.Bitmap;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.aa.arduinocarcontrol.streaming.StreamClient;

public class StreamClientViewModel extends ViewModel {
    private final MutableLiveData<Boolean> isConnected = new MutableLiveData<>(false);
    private final MutableLiveData<Bitmap> currentFrame = new MutableLiveData<>();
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
            public void onFrameReceived(Bitmap frame) {
                currentFrame.postValue(frame);
            }
        });
    }

    public void connect(String url) {
        if (!Boolean.TRUE.equals(isConnected.getValue())) {
            streamClient.startReceiving(url);
        }
    }

    public void disconnect() {
        if (Boolean.TRUE.equals(isConnected.getValue())) {
            streamClient.release();
        }
    }

    public LiveData<Boolean> getIsConnected() {
        return isConnected;
    }

    public LiveData<Bitmap> getCurrentFrame() {
        return currentFrame;
    }
}
