package com.aa.arduinocarcontrol.streaming;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.Image;
import android.os.IBinder;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.aa.arduinocarcontrol.R;

public class CameraStreamingService extends Service {
    private static final String TAG = "CameraStreamingService";
    
    private ServerSocket serverSocket;
    private ExecutorService clientExecutor;
    private ExecutorService cameraExecutor;
    private boolean isStreaming = false;
    private int streamPort = 8080;
    
    // Callback para recibir frames de la cámara
    private ImageAnalysis.Analyzer imageAnalyzer;
    private StreamingCallback streamingCallback;
    
    private List<Socket> connectedClients = new CopyOnWriteArrayList<>();
    private List<String> connectedIps = new CopyOnWriteArrayList<>();

    // Variable para almacenar el último frame
    private byte[] lastJpegData = null;
    private final Object frameLock = new Object();

    public interface StreamingCallback {
        void onFrameAvailable(byte[] jpegData);
        void onStreamingStarted();
        void onStreamingStopped();
        void onClientConnected(String clientIp);
        void onClientDisconnected(String clientIp);
    }
    
    @Override
    public void onCreate() {
        super.onCreate();
        clientExecutor = Executors.newCachedThreadPool();
        cameraExecutor = Executors.newSingleThreadExecutor();
        
        Log.d(TAG, "CameraStreamingService creado");
    }
    
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "onStartCommand llamado");
        if (intent != null) {
            streamPort = intent.getIntExtra("PORT", 8080);
            Log.d(TAG, "Iniciando streaming en puerto: " + streamPort);
            startStreaming();
        } else {
            Log.w(TAG, "Intent nulo en onStartCommand");
        }
        return START_STICKY;
    }
    
    // Método para recibir frames desde el exterior (desde ControlFragment)
    public void onFrameReceived(byte[] jpegData) {
        synchronized (frameLock) {
            this.lastJpegData = jpegData;
        }
        
        // Enviar frame a todos los clientes conectados
        if (isStreaming && !connectedClients.isEmpty()) {
            sendFrameToClients(jpegData);
        }
    }
    
    private void startStreaming() {
        if (isStreaming) {
            Log.w(TAG, "El streaming ya está activo");
            return;
        }
    
        // Convertir en servicio en primer plano (para Android 8+)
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
                .setSmallIcon(R.drawable.ic_camera) // Asegúrate de tener este icono
                .build();
            
            startForeground(1, notification);
        }
        
        
        cameraExecutor.execute(() -> {
            try {
                serverSocket = new ServerSocket(streamPort);
                isStreaming = true;
                
                if (streamingCallback != null) {
                    streamingCallback.onStreamingStarted();
                }
                
                Log.i(TAG, "✅ Servidor de streaming iniciado en puerto: " + streamPort);
                Log.i(TAG, "📡 Servidor listo para aceptar conexiones");
                
                // Mostrar información de conexión útil
                Log.i(TAG, "🌐 Para ver la cámara desde un navegador web:");
                Log.i(TAG, "   http://[IP_DEL_TELEFONO]:" + streamPort);
                
                // Mostrar toast en el hilo principal
                showToast("Servidor de cámara iniciado en puerto " + streamPort);
                
                while (isStreaming && !serverSocket.isClosed()) {
                    try {
                        Socket clientSocket = serverSocket.accept();
                        String clientIp = clientSocket.getInetAddress().getHostAddress();
                        
                        Log.i(TAG, "📱 Cliente conectado desde: " + clientIp);
                        
                        if (streamingCallback != null) {
                            streamingCallback.onClientConnected(clientIp);
                        }
                        
                        // Manejar cliente en hilo separado
                        clientExecutor.execute(() -> handleClient(clientSocket, clientIp));
                        
                    } catch (IOException e) {
                        if (isStreaming) {
                            Log.e(TAG, "❌ Error aceptando cliente: " + e.getMessage());
                        }
                    }
                }
            } catch (IOException e) {
                Log.e(TAG, "❌ Error al iniciar servidor de streaming: " + e.getMessage());
                showToast("Error al iniciar servidor: " + e.getMessage());
                stopStreaming();
            }
        });
    }
    
    // Método auxiliar para mostrar toasts desde el servicio
    private void showToast(String message) {
        // Usamos el contexto de la aplicación en lugar de requireContext()
        android.os.Handler handler = new android.os.Handler(getMainLooper());
        handler.post(() -> {
            Toast.makeText(getApplicationContext(), message, Toast.LENGTH_SHORT).show();
        });
    }
    
    private void handleClient(Socket clientSocket, String clientIp) {
        connectedClients.add(clientSocket);
        connectedIps.add(clientIp);
    
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
            OutputStream outputStream = clientSocket.getOutputStream();
            
            // Leer headers HTTP del cliente (navegador web)
            String line;
            StringBuilder headers = new StringBuilder();
            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                headers.append(line).append("\n");
                Log.d(TAG, "Header from " + clientIp + ": " + line);
            }
            
            // Enviar header HTTP para MJPEG stream (compatible con navegadores)
            String header = "HTTP/1.1 200 OK\r\n" +
                    "Connection: close\r\n" +
                    "Cache-Control: no-cache, no-store, must-revalidate\r\n" +
                    "Pragma: no-cache\r\n" +
                    "Expires: 0\r\n" +
                    "Content-Type: multipart/x-mixed-replace; boundary=--frameboundary\r\n" +
                    "Access-Control-Allow-Origin: *\r\n" +  // Permitir CORS para navegadores
                    "\r\n";
            
            outputStream.write(header.getBytes());
            outputStream.flush();
            
            Log.i(TAG, "📊 Enviando stream MJPEG a: " + clientIp);
            
            // Enviar frames periódicamente
            while (isStreaming && !clientSocket.isClosed()) {
                byte[] frameData;
                synchronized (frameLock) {
                    frameData = lastJpegData;
                }
                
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
                        
                        // Pequeña pausa para controlar FPS
                        Thread.sleep(100); // ~10 FPS
                        
                    } catch (IOException e) {
                        Log.e(TAG, "❌ Error enviando frame a " + clientIp + ": " + e.getMessage());
                        break;
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                } else {
                    // No hay frame disponible, esperar
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Error manejando cliente " + clientIp + ": " + e.getMessage());
        } finally {
            connectedClients.remove(clientSocket);
            connectedIps.remove(clientIp);
            try {
                clientSocket.close();
            } catch (IOException e) {
                Log.e(TAG, "Error cerrando socket del cliente: " + e.getMessage());
            }
            
            Log.i(TAG, "🔌 Cliente desconectado: " + clientIp);
            
            if (streamingCallback != null) {
                streamingCallback.onClientDisconnected(clientIp);
            }
        }
    }
    
    public void sendFrameToClients(byte[] jpegData) {
        if (!isStreaming || jpegData == null || connectedClients.isEmpty()) {
            return;
        }
        
        // Este método se mantiene para compatibilidad, pero ahora el envío se hace en handleClient
        Log.d(TAG, "Frame listo para streaming: " + jpegData.length + " bytes para " + connectedClients.size() + " clientes");
    }
    
    public void stopStreaming() {
        if (!isStreaming) {
            return;
        }
        
        Log.i(TAG, "🛑 Deteniendo servidor de streaming...");
        isStreaming = false;
        
        // Cerrar todas las conexiones de clientes
        for (Socket client : connectedClients) {
            try {
                client.close();
            } catch (IOException e) {
                Log.e(TAG, "Error cerrando socket del cliente: " + e.getMessage());
            }
        }
        connectedClients.clear();
        connectedIps.clear();
        
        // Cerrar server socket
        try {
            if (serverSocket != null) {
                serverSocket.close();
                serverSocket = null;
            }
        } catch (IOException e) {
            Log.e(TAG, "Error cerrando server socket: " + e.getMessage());
        }
        
        if (streamingCallback != null) {
            streamingCallback.onStreamingStopped();
        }
        
        showToast("Servidor de cámara detenido");
        Log.i(TAG, "✅ Servidor de streaming detenido");
    }
    
    public void setStreamingCallback(StreamingCallback callback) {
        this.streamingCallback = callback;
    }
    
    public ImageAnalysis.Analyzer getImageAnalyzer() {
        return imageAnalyzer;
    }
    
    public boolean isStreaming() {
        return isStreaming;
    }
    
    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "onDestroy llamado");
        stopStreaming();
        
        if (clientExecutor != null) {
            clientExecutor.shutdown();
        }
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
    }
    
    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    // Método para obtener IPs conectadas
    public List<String> getConnectedIps() {
        return new ArrayList<>(connectedIps);
    }
}