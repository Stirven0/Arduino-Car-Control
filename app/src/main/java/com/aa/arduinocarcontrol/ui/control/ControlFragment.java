package com.aa.arduinocarcontrol.ui.control;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.util.Size;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.aa.arduinocarcontrol.BluetoothViewModel;
import com.aa.arduinocarcontrol.CameraStreamingViewModel;
import com.aa.arduinocarcontrol.DrawerViewModel;
import com.aa.arduinocarcontrol.JoystickTcpViewModel;
import com.aa.arduinocarcontrol.MainActivity;
import com.aa.arduinocarcontrol.StreamClientViewModel;
import com.aa.arduinocarcontrol.databinding.FragmentControlBinding;
import com.aa.arduinocarcontrol.network.AppPrefs;
import com.aa.arduinocarcontrol.network.TcpClient;
import com.aa.arduinocarcontrol.streaming.CameraStreamingService;
import com.aa.game_controls.joystick.Joystick;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

public class ControlFragment extends Fragment implements Joystick.JoystickListener {

    private FragmentControlBinding binding;
    private DrawerViewModel drawerVM;
    private JoystickTcpViewModel joyVM;
    private CameraStreamingViewModel cameraVM;
    private BluetoothViewModel btVM;
    private StreamClientViewModel streamClienteVM;
    private AppPrefs appPrefs;
    private MainActivity act;

    private float xLeft = 0f, yLeft = 0f, xRight = 0f, yRight = 0f;

    private final String TAG = "Control";

    private long lastSend = 0;
    private static final long SEND_INTERVAL = 100;
    private float lastLX = 0f, lastLY = 0f, lastRX = 0f, lastRY = 0f;
    private static final float THRESHOLD = 0.05f;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentControlBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        act = (MainActivity) requireActivity();
        appPrefs = new AppPrefs(requireContext());

        drawerVM = new ViewModelProvider(act).get(DrawerViewModel.class);
        joyVM = act.provideJoystickVM();
        cameraVM = act.provideCameraVM();
        btVM = act.provideBluetoothVM();
        streamClienteVM = act.provideStreamClientVM();

        binding.Ljoystick.setJoystickListener(this);
        binding.Rjoystick.setJoystickListener(this);

        drawerVM.getDrawerSlideOffset().observe(getViewLifecycleOwner(), offset -> {
            float alpha = 1f - offset;
            binding.Ljoystick.setAlpha(alpha);
            binding.Rjoystick.setAlpha(alpha);
            float scale = 0.8f + 0.2f * (1f - offset);
            binding.Ljoystick.setScaleX(scale); binding.Ljoystick.setScaleY(scale);
            binding.Rjoystick.setScaleX(scale); binding.Rjoystick.setScaleY(scale);
        });
        drawerVM.isDrawerOpen().observe(getViewLifecycleOwner(), open -> {
            binding.Ljoystick.setVisibility(open ? View.INVISIBLE : View.VISIBLE);
            binding.Rjoystick.setVisibility(open ? View.INVISIBLE : View.VISIBLE);
        });
        drawerVM.areControlsEnabled().observe(getViewLifecycleOwner(), enabled -> {
            binding.Ljoystick.setEnabled(enabled);
            binding.Rjoystick.setEnabled(enabled);
        });

        applyMode();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (appPrefs.isControlMode()) {
            observeTcpClient();
        }
    }

    private void applyMode() {
        boolean isControl = appPrefs.isControlMode();

        if (isControl) {
            binding.cameraPreview.setVisibility(View.GONE);
            binding.remoteStreamView.setVisibility(View.VISIBLE);
            binding.Ljoystick.setVisibility(View.VISIBLE);
            binding.Rjoystick.setVisibility(View.VISIBLE);
            binding.telemetryBattery.setVisibility(View.VISIBLE);
            binding.telemetryStatus.setVisibility(View.VISIBLE);

            String ip = appPrefs.getTargetIp();
            if (!ip.isEmpty()) {
                streamClienteVM.connect("http://" + ip + ":8080");
            }

            streamClienteVM.getIsConnected().observe(getViewLifecycleOwner(), connected -> {
                binding.cameraStatus.setText(connected ? "Stream remoto conectado" : "Stream remoto desconectado");
            });

            streamClienteVM.getCurrentFrame().observe(getViewLifecycleOwner(), frame -> {
                if (frame != null) {
                    binding.remoteStreamView.setImageBitmap(frame);
                }
            });
        } else {
            binding.cameraPreview.setVisibility(View.VISIBLE);
            binding.remoteStreamView.setVisibility(View.GONE);
            binding.Ljoystick.setVisibility(View.GONE);
            binding.Rjoystick.setVisibility(View.GONE);
            binding.telemetryBattery.setVisibility(View.GONE);
            binding.telemetryStatus.setVisibility(View.GONE);

            startLocalCamera();

            cameraVM.isStreaming().observe(getViewLifecycleOwner(), isOn -> {
                binding.cameraStatus.setText(isOn ? "Stream servidor ON" : "Cámara Local");
            });
        }
    }

    private void startLocalCamera() {
        ProcessCameraProvider.getInstance(requireContext()).addListener(() -> {
            try {
                ProcessCameraProvider provider = ProcessCameraProvider.getInstance(requireContext()).get();
                Preview preview = new Preview.Builder().setTargetResolution(new Size(1280, 720)).build();
                preview.setSurfaceProvider(binding.cameraPreview.getSurfaceProvider());

                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setTargetResolution(new Size(640, 480))
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();
                analysis.setAnalyzer(ContextCompat.getMainExecutor(requireContext()), this::analyzeFrame);

                provider.unbindAll();
                provider.bindToLifecycle(getViewLifecycleOwner(), CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis);
            } catch (Exception e) { Log.e(TAG, "cámara", e); }
        }, ContextCompat.getMainExecutor(requireContext()));
    }

    private void analyzeFrame(@NonNull ImageProxy imageProxy) {
        if (imageProxy.getFormat() != ImageFormat.YUV_420_888) {
            imageProxy.close();
            return;
        }

        ByteBuffer yBuffer = imageProxy.getPlanes()[0].getBuffer();
        ByteBuffer uBuffer = imageProxy.getPlanes()[1].getBuffer();
        ByteBuffer vBuffer = imageProxy.getPlanes()[2].getBuffer();

        int ySize = yBuffer.remaining();
        int uSize = uBuffer.remaining();
        int vSize = vBuffer.remaining();

        byte[] nv21 = new byte[ySize + uSize + vSize];
        yBuffer.get(nv21, 0, ySize);
        vBuffer.get(nv21, ySize, vSize);
        uBuffer.get(nv21, ySize + vSize, uSize);

        YuvImage yuvImage = new YuvImage(nv21, ImageFormat.NV21, imageProxy.getWidth(), imageProxy.getHeight(), null);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        yuvImage.compressToJpeg(new Rect(0, 0, imageProxy.getWidth(), imageProxy.getHeight()), 50, out);
        byte[] jpegData = out.toByteArray();

        CameraStreamingService.postFrame(jpegData);

        imageProxy.close();
    }

    private void observeTcpClient() {
        TcpClient client = act.getTcpClient();
        if (client != null) {
            client.setListener(new TcpClient.Listener() {
                @Override
                public void onConnected() {
                    if (!isAdded()) return;
                    requireActivity().runOnUiThread(() -> binding.telemetryStatus.setText("TCP: Conectado"));
                }

                @Override
                public void onDisconnected() {
                    if (!isAdded()) return;
                    requireActivity().runOnUiThread(() -> binding.telemetryStatus.setText("TCP: Desconectado"));
                }

                @Override
                public void onCommandReceived(String line) {
                    if (!isAdded()) return;
                    if (line.startsWith("TEL:BAT,")) {
                        String mv = line.substring(8);
                        requireActivity().runOnUiThread(() ->
                                binding.telemetryBattery.setText("Batería: " + mv + " mV"));
                    }
                }

                @Override
                public void onError(String error) {
                    if (!isAdded()) return;
                    requireActivity().runOnUiThread(() -> binding.telemetryStatus.setText("TCP Error: " + error));
                }
            });
        }
    }

    @Override
    public void onJoystickMoved(float xPercent, float yPercent, int id) {
        if (!Boolean.TRUE.equals(drawerVM.areControlsEnabled().getValue())) return;

        long now = SystemClock.elapsedRealtime();
        if (now - lastSend < SEND_INTERVAL) return;

        if (id == binding.Ljoystick.getId()) {
            lastLX = xPercent;
            lastLY = yPercent;
        }
        if (id == binding.Rjoystick.getId()) {
            lastRX = xPercent;
            lastRY = yPercent;
        }

        if (Math.abs(lastLX - xPercent) < THRESHOLD &&
            Math.abs(lastLY - yPercent) < THRESHOLD &&
            Math.abs(lastRX - xPercent) < THRESHOLD &&
            Math.abs(lastRY - yPercent) < THRESHOLD) return;

        lastSend = now;

        int leftMotor = (int)(lastLY * 100);
        int rightMotor = (int)(lastRY * 100);

        if (Math.abs(leftMotor) < 5) leftMotor = 0;
        if (Math.abs(rightMotor) < 5) rightMotor = 0;

        String payload = "MOT:" + leftMotor + "," + rightMotor;

        if (appPrefs.isControlMode()) {
            act.sendTcpCommand(payload);
        } else {
            btVM.send(payload);
            joyVM.broadcast(payload);
        }
    }

    @Override
    public void onJoystickUp(float xPercent, float yPercent, int id) {
        String stop = "MOT:0,0";
        if (appPrefs.isControlMode()) {
            act.sendTcpCommand(stop);
        } else {
            btVM.send(stop);
            joyVM.broadcast(stop);
        }
    }
}
