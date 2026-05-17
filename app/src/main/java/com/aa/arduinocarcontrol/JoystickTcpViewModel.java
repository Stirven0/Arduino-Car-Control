package com.aa.arduinocarcontrol;

import androidx.lifecycle.ViewModel;

import com.aa.arduinocarcontrol.network.TcpCommandServer;

public class JoystickTcpViewModel extends ViewModel {
    private final TcpCommandServer server = new TcpCommandServer();

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop();
    }

    public void broadcast(String msg) {
        server.broadcast(msg);
    }

    public TcpCommandServer getServer() {
        return server;
    }
}
