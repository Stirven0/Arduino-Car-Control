package com.aa.arduinocarcontrol;

// DrawerViewModel.java
// Ajusta el package a tu proyecto

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class DrawerViewModel extends ViewModel {
    private final MutableLiveData<Float> drawerSlideOffset = new MutableLiveData<>(0f);
    private final MutableLiveData<Boolean> drawerOpen = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> controlsEnabled = new MutableLiveData<>(true);

    public LiveData<Float> getDrawerSlideOffset() {
        return drawerSlideOffset;
    }

    public LiveData<Boolean> isDrawerOpen() {
        return drawerOpen;
    }

    public LiveData<Boolean> areControlsEnabled() {
        return controlsEnabled;
    }

    public void setDrawerSlideOffset(float offset) {
        drawerSlideOffset.setValue(offset);
    }

    public void setDrawerOpen(boolean open) {
        drawerOpen.setValue(open);
        // Cuando el drawer está abierto, deshabilitar controles
        controlsEnabled.setValue(!open);
    }

    public void setControlsEnabled(boolean enabled) {
        controlsEnabled.setValue(enabled);
    }
}