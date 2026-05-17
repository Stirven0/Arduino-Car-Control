package com.aa.arduinocarcontrol.network;

import android.util.Log;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

public class TcpCommandServer {
    private static final String TAG = "TcpCommandServer";
    private static final int PORT = 8081;

    private ServerSocket serverSocket;
    private final CopyOnWriteArrayList<ClientHandler> clients = new CopyOnWriteArrayList<>();
    private volatile boolean running = false;
    private CommandListener commandListener;

    public interface CommandListener {
        void onCommandReceived(String command, ClientHandler client);
    }

    public void setCommandListener(CommandListener listener) {
        this.commandListener = listener;
    }

    public void start() {
        if (running) return;
        running = true;
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                serverSocket = new ServerSocket(PORT);
                Log.i(TAG, "TCP Command Server iniciado en puerto " + PORT);
                while (running) {
                    try {
                        Socket socket = serverSocket.accept();
                        ClientHandler handler = new ClientHandler(socket);
                        clients.add(handler);
                        new Thread(handler).start();
                    } catch (IOException e) {
                        if (running) Log.e(TAG, "Error aceptando cliente: " + e.getMessage());
                    }
                }
            } catch (IOException e) {
                Log.e(TAG, "Error iniciando server: " + e.getMessage());
            }
        });
    }

    public void stop() {
        running = false;
        for (ClientHandler c : clients) c.close();
        clients.clear();
        try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) { }
    }

    public void broadcast(String msg) {
        for (ClientHandler c : clients) c.send(msg);
    }

    public class ClientHandler implements Runnable {
        private final Socket socket;
        private PrintWriter out;
        private BufferedReader in;
        private String remoteIp;

        public ClientHandler(Socket socket) {
            this.socket = socket;
            this.remoteIp = socket.getInetAddress().getHostAddress();
        }

        @Override
        public void run() {
            try {
                out = new PrintWriter(socket.getOutputStream(), true);
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

                String line;
                while (running && (line = in.readLine()) != null) {
                    Log.d(TAG, "Recibido de " + remoteIp + ": " + line);
                    if (commandListener != null) {
                        commandListener.onCommandReceived(line, this);
                    }
                }
            } catch (IOException e) {
                Log.e(TAG, "Error con cliente " + remoteIp + ": " + e.getMessage());
            } finally {
                close();
                clients.remove(this);
            }
        }

        public void send(String msg) {
            if (out != null && !socket.isClosed()) {
                out.println(msg);
            }
        }

        public void close() {
            try { if (in != null) in.close(); } catch (IOException ignored) { }
            try { if (out != null) out.close(); } catch (Exception ignored) { }
            try { if (socket != null) socket.close(); } catch (IOException ignored) { }
        }

        public String getRemoteIp() { return remoteIp; }
        public boolean isConnected() { return socket != null && socket.isConnected() && !socket.isClosed(); }
    }
}
