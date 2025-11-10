package com.aa.arduinocarcontrol.streaming;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import java.io.BufferedInputStream;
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
        // No creamos executor aquí para evitar que quede "muerto"
    }

    public void setStreamListener(StreamListener listener) {
        this.streamListener = listener;
    }

    public void startReceiving(String url) {
        if (isReceiving) return; // evita doble clic
        this.streamUrl = url;
        isReceiving = true;

        // ✅ Creamos un NUEVO executor cada vez
        executor = Executors.newSingleThreadExecutor();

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
                String boundary = findBoundary(dataInputStream);
                if (boundary == null) break;

                int contentLength = readHeaders(dataInputStream);
                if (contentLength <= 0) continue;

                byte[] jpegData = new byte[contentLength];
                dataInputStream.readFully(jpegData);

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
            if (sb.toString().endsWith("--frame")) {
                return sb.toString().trim();
            }
            if (sb.length() > 1000) return null;
        }
        return null;
    }

    private int readHeaders(DataInputStream dis) throws IOException {
        String line;
        int contentLength = -1;
        while (!(line = dis.readLine()).isEmpty()) {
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
        // ❌ No hagas shutdown aquí
    }

    public void release() {
        stopReceiving();
        if (executor != null) executor.shutdownNow();
    }

    public boolean isReceiving() {
        return isReceiving;
    }
}
