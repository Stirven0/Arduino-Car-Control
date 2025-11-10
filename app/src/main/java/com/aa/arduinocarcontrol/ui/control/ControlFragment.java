package com.aa.arduinocarcontrol.ui.control;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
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
import com.aa.arduinocarcontrol.streaming.StreamClient;
import com.aa.arduinocarcontrol.ui.configuracion.ConfiguracionFragment;
import com.aa.game_controls.joystick.Joystick;

public class ControlFragment extends Fragment implements Joystick.JoystickListener {

    private FragmentControlBinding binding;
    private DrawerViewModel drawerVM;
    private JoystickTcpViewModel joyVM;
    private CameraStreamingViewModel cameraVM;
    private BluetoothViewModel btVM;
    private StreamClientViewModel streamClienteVM;

    /*  joysticks valores  */
    private float xLeft = 0f, yLeft = 0f, xRight = 0f, yRight = 0f;

    /*  cámara  */
    private boolean isRemote = false;
    private ProcessCameraProvider cameraProvider;
    private final String TAG = "Control";
    
    
    /*  variables miembro  */
    private long lastSend = 0;
    private static final long SEND_INTERVAL = 100; // 10 Hz
    private float lastLX = 0f, lastLY = 0f, lastRX = 0f, lastRY = 0f;
    private static final float THRESHOLD = 0.05f;   // 5 %

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentControlBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        MainActivity act = (MainActivity) requireActivity();
        drawerVM = new ViewModelProvider(act).get(DrawerViewModel.class);
        joyVM = act.provideJoystickVM();
        cameraVM = act.provideCameraVM();
        btVM = act.provideBluetoothVM();
        streamClienteVM = act.provideStreamClientVM();
        binding.Ljoystick.setJoystickListener(this);
        binding.Rjoystick.setJoystickListener(this);

        /*  observar drawer  */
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
        
        streamClienteVM.getIsConnected().observe(getViewLifecycleOwner(), isConneted -> {
            
        });
        /*  cámara local  */
        startLocalCamera();

        /*  listener del stream remoto (si se conecta)  */

        cameraVM.isStreaming().observe(getViewLifecycleOwner(), isOn -> {
            binding.cameraStatus.setText(isOn ? "Stream servidor ON" : "Cámara Local");
        });

    }
    
    /* ----------  joysticks  ---------- */
@Override
public void onJoystickMoved(float xPercent, float yPercent, int id) {
    if (!Boolean.TRUE.equals(drawerVM.areControlsEnabled().getValue())) return;

    long now = SystemClock.elapsedRealtime();
    if (now - lastSend < SEND_INTERVAL) return;          // frecuencia limitada
    
    if(id == binding.Ljoystick.getId()) {
    	lastLX = xPercent;
        lastLY = yPercent;
    }
    if(id == binding.Rjoystick.getId()) {
    	lastRX = xPercent;
        lastRY = yPercent;
    }
    if(now - lastSend < SEND_INTERVAL) return;
    
    if (Math.abs(lastLX - xPercent) < THRESHOLD &&
        Math.abs(lastLY - yPercent) < THRESHOLD &&
        Math.abs(lastRX - xPercent) < THRESHOLD &&
        Math.abs(lastRY - yPercent) < THRESHOLD) return;  // sin cambio significativo

    lastSend = now;

    /*  envío compacto  */
    String payload = "L" + (int)(lastLX * 100) + "," + (int)(lastLY * 100) +
                        "|R" + (int)(lastRX * 100) + "," + (int)(lastRY * 100);
    
    btVM.send(payload);   // solo 7 bytes ej: "R75,-30"
    joyVM.broadcast(payload);
}

@Override
public void onJoystickUp(float xPercent, float yPercent, int id) {
    if (id == binding.Ljoystick.getId()) {
        btVM.send("L0,0");
        joyVM.broadcast("L0,0");
    }
}


    /* ----------  cámara local  ---------- */
    private void startLocalCamera() {
        ProcessCameraProvider.getInstance(requireContext()).addListener(() -> {
            try {
                ProcessCameraProvider provider = ProcessCameraProvider.getInstance(requireContext()).get();
                Preview preview = new Preview.Builder().setTargetResolution(new Size(1280, 720)).build();
                preview.setSurfaceProvider(binding.cameraPreview.getSurfaceProvider());
                provider.unbindAll();
                provider.bindToLifecycle(getViewLifecycleOwner(), CameraSelector.DEFAULT_BACK_CAMERA, preview);
            } catch (Exception e) { Log.e(TAG, "cámara", e); }
        }, ContextCompat.getMainExecutor(requireContext()));
    }
}
