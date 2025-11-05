package com.aa.arduinocarcontrol.bluetooth;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

public class BluetoothConnectionService {
    private static final String TAG = "BluetoothConnection";
    private static final UUID MY_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    
    private BluetoothAdapter bluetoothAdapter;
    private BluetoothSocket socket;
    private InputStream inputStream;
    private OutputStream outputStream;
    private ConnectThread connectThread;
    
    private ConnectionListener connectionListener;
    
    public interface ConnectionListener {
        void onConnectionSuccess(BluetoothDevice device);
        void onConnectionFailed(BluetoothDevice device, String error);
        void onConnectionLost();
        void onDataReceived(String data);
    }
    
    public BluetoothConnectionService(BluetoothAdapter adapter) {
        this.bluetoothAdapter = adapter;
    }
    
    public void setConnectionListener(ConnectionListener listener) {
        this.connectionListener = listener;
    }
    
    public void connectToDevice(BluetoothDevice device) {
        if (connectThread != null) {
            connectThread.cancel();
        }
        
        connectThread = new ConnectThread(device);
        connectThread.start();
    }
    
    public void disconnect() {
        if (connectThread != null) {
            connectThread.cancel();
            connectThread = null;
        }
        
        closeSocket();
    }
    
    public boolean isConnected() {
        return socket != null && socket.isConnected();
    }
    
    public void sendData(String data) {
        if (outputStream != null && isConnected()) {
            try {
                outputStream.write(data.getBytes());
                outputStream.write('\n');
            } catch (IOException e) {
                Log.e(TAG, "Error al enviar datos: " + e.getMessage());
                if (connectionListener != null) {
                    connectionListener.onConnectionLost();
                }
            }
        }
    }
    
    private void closeSocket() {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException e) {
                Log.e(TAG, "Error al cerrar socket: " + e.getMessage());
            }
            socket = null;
        }
        
        inputStream = null;
        outputStream = null;
    }
    
    private class ConnectThread extends Thread {
        private final BluetoothDevice device;
        
        public ConnectThread(BluetoothDevice device) {
            this.device = device;
            
            try {
                socket = device.createRfcommSocketToServiceRecord(MY_UUID);
            } catch (IOException e) {
                Log.e(TAG, "Error al crear socket: " + e.getMessage());
                socket = null;
            }
        }
        
        @Override
        public void run() {
            bluetoothAdapter.cancelDiscovery();
            
            if (socket == null) {
                notifyConnectionFailed("No se pudo crear el socket");
                return;
            }
            
            try {
                socket.connect();
                inputStream = socket.getInputStream();
                outputStream = socket.getOutputStream();
                
                notifyConnectionSuccess();
                new ReceiveThread().start();
                
            } catch (IOException e) {
                Log.e(TAG, "Error al conectar: " + e.getMessage());
                closeSocket();
                notifyConnectionFailed(e.getMessage());
            }
        }
        
        public void cancel() {
            closeSocket();
        }
        
        private void notifyConnectionSuccess() {
            if (connectionListener != null) {
                connectionListener.onConnectionSuccess(device);
            }
        }
        
        private void notifyConnectionFailed(String error) {
            if (connectionListener != null) {
                connectionListener.onConnectionFailed(device, error);
            }
        }
    }
    
    private class ReceiveThread extends Thread {
        @Override
        public void run() {
            byte[] buffer = new byte[1024];
            int bytes;
            
            while (socket != null && socket.isConnected() && !Thread.currentThread().isInterrupted()) {
                try {
                    bytes = inputStream.read(buffer);
                    String receivedData = new String(buffer, 0, bytes);
                    
                    if (connectionListener != null) {
                        connectionListener.onDataReceived(receivedData.trim());
                    }
                    
                } catch (IOException e) {
                    Log.e(TAG, "Error al recibir datos: " + e.getMessage());
                    if (connectionListener != null) {
                        connectionListener.onConnectionLost();
                    }
                    break;
                }
            }
        }
    }
}