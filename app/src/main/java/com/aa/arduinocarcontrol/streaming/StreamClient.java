package com.aa.arduinocarcontrol.streaming;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class StreamClient {
    private static final String TAG = "StreamClient";
    
    private ExecutorService executor;
    private StreamListener streamListener;
    private boolean isReceiving = false;
    private String streamUrl;
    
    public interface StreamListener {
        void onFrameReceived(Bitmap frame);
        void onConnectionEstablished();
        void onConnectionLost();
        void onError(String error);
    }
    
    public StreamClient() {
        executor = Executors.newSingleThreadExecutor();
    }
    
    public void setStreamListener(StreamListener listener) {
        this.streamListener = listener;
    }
    
    public void startReceiving(String url) {
        this.streamUrl = url;
        isReceiving = true;
        
        executor.execute(() -> {
            HttpURLConnection connection = null;
            InputStream inputStream = null;
            
            try {
                URL streamUrl = new URL(url);
                connection = (HttpURLConnection) streamUrl.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(10000);
                
                int responseCode = connection.getResponseCode();
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    throw new IOException("HTTP error code: " + responseCode);
                }
                
                inputStream = new BufferedInputStream(connection.getInputStream());
                
                if (streamListener != null) {
                    streamListener.onConnectionEstablished();
                }
                
                readMjpegStream(inputStream);
                
            } catch (Exception e) {
                Log.e(TAG, "Stream connection error: " + e.getMessage());
                if (streamListener != null) {
                    streamListener.onError(e.getMessage());
                }
            } finally {
                if (inputStream != null) {
                    try {
                        inputStream.close();
                    } catch (IOException e) {
                        Log.e(TAG, "Error closing input stream: " + e.getMessage());
                    }
                }
                if (connection != null) {
                    connection.disconnect();
                }
                
                if (streamListener != null) {
                    streamListener.onConnectionLost();
                }
            }
        });
    }
    
    private void readMjpegStream(InputStream inputStream) throws IOException {
        DataInputStream dataInputStream = new DataInputStream(inputStream);
        
        while (isReceiving) {
            try {
                // Leer hasta encontrar el boundary
                String boundary = findBoundary(dataInputStream);
                if (boundary == null) break;
                
                // Leer headers
                int contentLength = readHeaders(dataInputStream);
                if (contentLength <= 0) continue;
                
                // Leer datos JPEG
                byte[] jpegData = new byte[contentLength];
                dataInputStream.readFully(jpegData);
                
                // Convertir a Bitmap
                Bitmap frame = BitmapFactory.decodeByteArray(jpegData, 0, jpegData.length);
                if (frame != null && streamListener != null) {
                    streamListener.onFrameReceived(frame);
                }
                
            } catch (Exception e) {
                Log.e(TAG, "Error reading MJPEG stream: " + e.getMessage());
                break;
            }
        }
    }
    
    private String findBoundary(DataInputStream dis) throws IOException {
        StringBuilder sb = new StringBuilder();
        int b;
        
        while ((b = dis.read()) != -1) {
            sb.append((char) b);
            String current = sb.toString();
            
            if (current.endsWith("--frame")) {
                return current.trim();
            }
            
            // Limitar la longitud para evitar memory leaks
            if (sb.length() > 1000) {
                return null;
            }
        }
        return null;
    }
    
    private int readHeaders(DataInputStream dis) throws IOException {
        StringBuilder header = new StringBuilder();
        String line;
        int contentLength = -1;
        
        while (!(line = dis.readLine()).isEmpty()) {
            header.append(line).append("\n");
            
            if (line.startsWith("Content-Length:")) {
                String[] parts = line.split(":");
                if (parts.length > 1) {
                    try {
                        contentLength = Integer.parseInt(parts[1].trim());
                    } catch (NumberFormatException e) {
                        Log.e(TAG, "Invalid Content-Length: " + parts[1]);
                    }
                }
            }
        }
        
        return contentLength;
    }
    
    public void stopReceiving() {
        isReceiving = false;
        executor.shutdown();
    }
    
    public boolean isReceiving() {
        return isReceiving;
    }
}