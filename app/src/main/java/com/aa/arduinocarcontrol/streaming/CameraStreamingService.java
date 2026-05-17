package com.aa.arduinocarcontrol.streaming;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import com.aa.arduinocarcontrol.R;

public class CameraStreamingService extends Service {
    private static final String TAG = "CameraStreamingService";

    private ServerSocket serverSocket;
    private ExecutorService clientExecutor;
    private ExecutorService serverExecutor;
    private boolean isStreaming = false;
    private int streamPort = 8080;

    private final CopyOnWriteArrayList<Socket> connectedClients = new CopyOnWriteArrayList<>();
    private final CopyOnWriteArrayList<String> connectedIps = new CopyOnWriteArrayList<>();

    private static final AtomicReference<byte[]> lastJpegData = new AtomicReference<>(null);

    public static void postFrame(byte[] jpegData) {
        lastJpegData.set(jpegData);
    }

    public interface StreamingCallback {
        void onStreamingStarted();
        void onStreamingStopped();
        void onClientConnected(String clientIp);
        void onClientDisconnected(String clientIp);
    }

    private StreamingCallback streamingCallback;

    @Override
    public void onCreate() {
        super.onCreate();
        clientExecutor = Executors.newCachedThreadPool();
        serverExecutor = Executors.newSingleThreadExecutor();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            streamPort = intent.getIntExtra("PORT", 8080);
            startStreaming();
        }
        return START_STICKY;
    }

    private void startStreaming() {
        if (isStreaming) return;

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    "camera_streaming_channel",
                    "Camera Streaming Service",
                    NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            manager.createNotificationChannel(channel);

            Notification notification = new Notification.Builder(this, "camera_streaming_channel")
                    .setContentTitle("Transmisión de Cámara")
                    .setContentText("Transmitiendo cámara en tiempo real")
                    .setSmallIcon(R.drawable.ic_camera)
                    .build();

            startForeground(1, notification);
        }

        serverExecutor.execute(() -> {
            try {
                serverSocket = new ServerSocket(streamPort);
                isStreaming = true;
                Log.i(TAG, "Servidor MJPEG iniciado en puerto " + streamPort);

                if (streamingCallback != null) streamingCallback.onStreamingStarted();

                while (isStreaming && !serverSocket.isClosed()) {
                    try {
                        Socket clientSocket = serverSocket.accept();
                        String clientIp = clientSocket.getInetAddress().getHostAddress();
                        connectedClients.add(clientSocket);
                        connectedIps.add(clientIp);
                        Log.i(TAG, "Cliente conectado: " + clientIp);

                        if (streamingCallback != null) streamingCallback.onClientConnected(clientIp);

                        clientExecutor.execute(() -> handleClient(clientSocket, clientIp));
                    } catch (IOException e) {
                        if (isStreaming) Log.e(TAG, "Error accept: " + e.getMessage());
                    }
                }
            } catch (IOException e) {
                Log.e(TAG, "Error server socket: " + e.getMessage());
                stopStreaming();
            }
        });
    }

    private void handleClient(Socket clientSocket, String clientIp) {
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
            OutputStream outputStream = clientSocket.getOutputStream();

            String line;
            while ((line = reader.readLine()) != null && !line.isEmpty()) {
            }

            String header = "HTTP/1.1 200 OK\r\n" +
                    "Connection: close\r\n" +
                    "Cache-Control: no-cache, no-store, must-revalidate\r\n" +
                    "Pragma: no-cache\r\n" +
                    "Expires: 0\r\n" +
                    "Content-Type: multipart/x-mixed-replace; boundary=--frameboundary\r\n" +
                    "Access-Control-Allow-Origin: *\r\n" +
                    "\r\n";

            outputStream.write(header.getBytes());
            outputStream.flush();

            while (isStreaming && !clientSocket.isClosed()) {
                byte[] frameData = lastJpegData.get();

                if (frameData != null && frameData.length > 0) {
                    try {
                        String frameHeader =
                                "--frameboundary\r\n" +
                                "Content-Type: image/jpeg\r\n" +
                                "Content-Length: " + frameData.length + "\r\n" +
                                "\r\n";

                        outputStream.write(frameHeader.getBytes());
                        outputStream.write(frameData);
                        outputStream.write("\r\n".getBytes());
                        outputStream.flush();

                        Thread.sleep(100);
                    } catch (IOException e) {
                        break;
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                } else {
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error cliente " + clientIp + ": " + e.getMessage());
        } finally {
            connectedClients.remove(clientSocket);
            connectedIps.remove(clientIp);
            try { clientSocket.close(); } catch (IOException ignored) { }
            Log.i(TAG, "Cliente desconectado: " + clientIp);
            if (streamingCallback != null) streamingCallback.onClientDisconnected(clientIp);
        }
    }

    public void stopStreaming() {
        if (!isStreaming) return;
        isStreaming = false;
        for (Socket s : connectedClients) {
            try { s.close(); } catch (IOException ignored) { }
        }
        connectedClients.clear();
        connectedIps.clear();
        try { if (serverSocket != null) serverSocket.close(); } catch (IOException ignored) { }
        if (streamingCallback != null) streamingCallback.onStreamingStopped();
    }

    public void setStreamingCallback(StreamingCallback callback) {
        this.streamingCallback = callback;
    }

    public boolean isStreaming() { return isStreaming; }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopStreaming();
        if (clientExecutor != null) clientExecutor.shutdown();
        if (serverExecutor != null) serverExecutor.shutdown();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }
}
