package com.aa.arduinocarcontrol.network;

import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;

public class TcpClient {
    private static final String TAG = "TcpClient";

    private final String host;
    private final int port;
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;
    private Thread readerThread;
    private volatile boolean running = false;
    private volatile Listener listener;

    public interface Listener {
        void onConnected();
        void onDisconnected();
        void onCommandReceived(String line);
        void onError(String error);
    }

    public TcpClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void connect() {
        if (running) return;
        running = true;
        new Thread(() -> {
            try {
                socket = new Socket();
                socket.connect(new InetSocketAddress(host, port), 5000);
                out = new PrintWriter(socket.getOutputStream(), true);
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

                Listener l = listener;
                if (l != null) l.onConnected();

                String line;
                while (running && (line = in.readLine()) != null) {
                    l = listener;
                    if (l != null) l.onCommandReceived(line);
                }
            } catch (IOException e) {
                Log.e(TAG, "Connection error: " + e.getMessage());
                Listener l = listener;
                if (l != null) l.onError(e.getMessage());
            } finally {
                cleanup();
                Listener l = listener;
                if (l != null) l.onDisconnected();
            }
        }).start();
    }

    public void send(String msg) {
        if (out != null && running) {
            out.println(msg);
        }
    }

    public void disconnect() {
        running = false;
        cleanup();
    }

    private void cleanup() {
        try { if (in != null) in.close(); } catch (IOException ignored) { }
        try { if (out != null) out.close(); } catch (Exception ignored) { }
        try { if (socket != null) socket.close(); } catch (IOException ignored) { }
        in = null;
        out = null;
        socket = null;
    }

    public boolean isConnected() {
        return socket != null && socket.isConnected() && !socket.isClosed();
    }
}
