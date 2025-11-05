package com.aa.arduinocarcontrol;

import androidx.lifecycle.ViewModel;

import java.io.IOException;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

public class JoystickTcpViewModel extends ViewModel {
    private static final int PORT = 8081;
    private ServerSocket serverSocket;
    private final CopyOnWriteArrayList<Socket> clients = new CopyOnWriteArrayList<>();
    private volatile boolean running = false;

    public void start() {
        if (running) return;
        running = true;
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                serverSocket = new ServerSocket(PORT);
                while (running) {
                    Socket s = serverSocket.accept();
                    clients.add(s);
                }
            } catch (IOException ignore) { }
        });
    }

    public void stop() {
        running = false;
        try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignore) { }
        for (Socket s : clients) try { s.close(); } catch (IOException ignore) { }
        clients.clear();
    }

    public void broadcast(String msg) {
        for (Socket s : clients) {
            try {
                if (!s.isClosed()) {
                    PrintWriter out = new PrintWriter(s.getOutputStream(), true);
                    out.println(msg);
                }
            } catch (IOException ignore) { }
        }
    }
}
