package com.aa.arduinocarcontrol.network;

import com.aa.arduinocarcontrol.BluetoothViewModel;
import com.aa.arduinocarcontrol.bluetooth.BluetoothConnectionService;

public class CommandBridge implements BluetoothConnectionService.ConnectionListener {

    private final TcpCommandServer tcpServer;
    private final BluetoothViewModel btVM;

    public CommandBridge(TcpCommandServer tcpServer, BluetoothViewModel btVM) {
        this.tcpServer = tcpServer;
        this.btVM = btVM;

        tcpServer.setCommandListener((command, client) -> {
            btVM.send(command);
        });
    }

    @Override
    public void onConnectionSuccess(android.bluetooth.BluetoothDevice device) { }

    @Override
    public void onConnectionFailed(android.bluetooth.BluetoothDevice device, String error) { }

    @Override
    public void onConnectionLost() { }

    @Override
    public void onDataReceived(String data) {
        tcpServer.broadcast(data);
    }
}
