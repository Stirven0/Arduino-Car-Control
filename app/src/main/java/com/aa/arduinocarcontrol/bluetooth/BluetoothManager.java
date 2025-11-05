package com.aa.arduinocarcontrol.bluetooth;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class BluetoothManager {
    private static final String TAG = "BluetoothManager";
    
    private Context context;
    private BluetoothAdapter bluetoothAdapter;
    private BluetoothStateListener stateListener;
    private List<BluetoothDevice> pairedDevices = new ArrayList<>();
    
    public interface BluetoothStateListener {
        void onBluetoothStateChanged(boolean enabled);
        void onBluetoothTurningOn();
        void onBluetoothTurningOff();
        void onBluetoothNotAvailable();
        void onBluetoothEnableRequested();
    }
    
    public BluetoothManager(Context context) {
        this.context = context;
        initialize();
    }
    
    private void initialize() {
        bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
        registerBluetoothReceiver();
    }
    
    public BluetoothAdapter getBluetoothAdapter() {
        return bluetoothAdapter;
    }
    
    public boolean isBluetoothAvailable() {
        return bluetoothAdapter != null;
    }
    
    public boolean isBluetoothEnabled() {
        return bluetoothAdapter != null && bluetoothAdapter.isEnabled();
    }
    
    public void setStateListener(BluetoothStateListener listener) {
        this.stateListener = listener;
        if (stateListener != null) {
            if (!isBluetoothAvailable()) {
                stateListener.onBluetoothNotAvailable();
            } else {
                stateListener.onBluetoothStateChanged(isBluetoothEnabled());
            }
        }
    }
    
    // MÉTODO CORREGIDO: Usar Intent para activar Bluetooth
    public boolean enableBluetooth() {
        if (!isBluetoothAvailable()) {
            Log.w(TAG, "Bluetooth no disponible");
            return false;
        }
        
        if (!checkBluetoothPermissions()) {
            Log.w(TAG, "Permisos de Bluetooth no concedidos");
            return false;
        }
        
        if (!bluetoothAdapter.isEnabled()) {
            try {
                // Notificar que se está solicitando activar Bluetooth
                if (stateListener != null) {
                    stateListener.onBluetoothEnableRequested();
                }
                
                // Intent para solicitar al usuario que active Bluetooth
                Intent enableBtIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE);
                enableBtIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(enableBtIntent);
                
                return true; // El Intent se lanzó correctamente
            } catch (SecurityException e) {
                Log.e(TAG, "Error de seguridad al activar Bluetooth: " + e.getMessage());
                return false;
            } catch (Exception e) {
                Log.e(TAG, "Error al activar Bluetooth: " + e.getMessage());
                return false;
            }
        }
        return true; // Ya está activado
    }
    
    public boolean disableBluetooth() {
        if (!isBluetoothAvailable()) {
            return false;
        }
        
        if (bluetoothAdapter.isEnabled()) {
            try {
                return bluetoothAdapter.disable();
            } catch (SecurityException e) {
                Log.e(TAG, "Error de seguridad al desactivar Bluetooth: " + e.getMessage());
                return false;
            }
        }
        return true;
    }
    
    public List<BluetoothDevice> getPairedDevices() {
        pairedDevices.clear();
        
        if (!isBluetoothAvailable() || !isBluetoothEnabled()) {
            return pairedDevices;
        }
        
        if (!checkBluetoothPermissions()) {
            return pairedDevices;
        }
        
        try {
            Set<BluetoothDevice> devices = bluetoothAdapter.getBondedDevices();
            pairedDevices.addAll(devices);
        } catch (SecurityException e) {
            Log.e(TAG, "Error de permisos al obtener dispositivos emparejados: " + e.getMessage());
        }
        
        return pairedDevices;
    }
    
    public String getDeviceDisplayName(BluetoothDevice device) {
        String name = device.getName();
        return name != null ? name : "Dispositivo sin nombre";
    }
    
    private boolean checkBluetoothPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) 
                    == PackageManager.PERMISSION_GRANTED;
        } else {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) 
                    == PackageManager.PERMISSION_GRANTED;
        }
    }
    
    private void registerBluetoothReceiver() {
        if (!isBluetoothAvailable()) return;
        
        try {
            IntentFilter filter = new IntentFilter();
            filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
            
            context.registerReceiver(bluetoothReceiver, filter);
        } catch (Exception e) {
            Log.e(TAG, "Error al registrar BluetoothReceiver: " + e.getMessage());
        }
    }
    
    private final BroadcastReceiver bluetoothReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            
            if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)) {
                final int state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR);
                
                if (stateListener != null) {
                    switch (state) {
                        case BluetoothAdapter.STATE_ON:
                            stateListener.onBluetoothStateChanged(true);
                            break;
                        case BluetoothAdapter.STATE_OFF:
                            stateListener.onBluetoothStateChanged(false);
                            break;
                        case BluetoothAdapter.STATE_TURNING_ON:
                            stateListener.onBluetoothTurningOn();
                            break;
                        case BluetoothAdapter.STATE_TURNING_OFF:
                            stateListener.onBluetoothTurningOff();
                            break;
                    }
                }
            }
        }
    };
    
    public void cleanup() {
        try {
            context.unregisterReceiver(bluetoothReceiver);
        } catch (Exception e) {
            // Receiver no estaba registrado
        }
    }
}





