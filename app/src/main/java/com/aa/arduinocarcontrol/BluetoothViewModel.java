package com.aa.arduinocarcontrol;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.aa.arduinocarcontrol.bluetooth.BluetoothConnectionService;

public class BluetoothViewModel extends ViewModel {
    private final MutableLiveData<BluetoothConnectionService> service =
            new MutableLiveData<>();

    /* ---- expón la conexión ---- */
    public void setService(BluetoothConnectionService s) { service.setValue(s); }
    public LiveData<BluetoothConnectionService> getService() { return service; }

    /* ---- utilidades ---- */
    public void send(String msg) {
        BluetoothConnectionService s = service.getValue();
        if (s != null && s.isConnected()) s.sendData(msg);
    }
}
