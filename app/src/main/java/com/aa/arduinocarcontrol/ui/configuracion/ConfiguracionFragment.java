package com.aa.arduinocarcontrol.ui.configuracion;

import android.Manifest;
import android.bluetooth.BluetoothDevice;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.aa.arduinocarcontrol.BluetoothViewModel;
import com.aa.arduinocarcontrol.CameraStreamingViewModel;
import com.aa.arduinocarcontrol.JoystickTcpViewModel;
import com.aa.arduinocarcontrol.MainActivity;
import com.aa.arduinocarcontrol.R;
import com.aa.arduinocarcontrol.StreamClientViewModel;
import com.aa.arduinocarcontrol.bluetooth.BluetoothConnectionService;
import com.aa.arduinocarcontrol.bluetooth.BluetoothManager;
import com.aa.arduinocarcontrol.databinding.FragmetConfiguracionBinding;
import com.aa.arduinocarcontrol.streaming.StreamClient;

import java.util.ArrayList;
import java.util.List;

public class ConfiguracionFragment extends Fragment implements BluetoothConnectionService.ConnectionListener {

    private FragmetConfiguracionBinding binding;
    private BluetoothManager btManager;
    private BluetoothViewModel btVM;
    private CameraStreamingViewModel cameraVM;
    private JoystickTcpViewModel joystickVM;
    private StreamClientViewModel streamClientVM;
    private StreamClient streamClient = new StreamClient();
    private boolean isReceiving = false;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmetConfiguracionBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        MainActivity act = (MainActivity) requireActivity();
        btVM = act.provideBluetoothVM();
        cameraVM = act.provideCameraVM();
        btManager = new BluetoothManager(requireContext());
        streamClientVM = act.provideStreamClientVM();
        joystickVM = act.provideJoystickVM();   // <-- nuevo

        streamClientVM.getIsConnected().observe(getViewLifecycleOwner(), isConneted -> {
            binding.connectButton.setText(isConneted ? "Desconectar": "Conectar");
        });
        binding.bluetoothSwitch.setOnCheckedChangeListener((b, checked) -> {
            if (checked) btManager.enableBluetooth(); else btManager.disableBluetooth();
        });
        binding.bluetoothDevicesLabel.setOnClickListener(v -> showPairedDevices());
        binding.cameraSwitch.setOnCheckedChangeListener((b, checked) -> {
    if (checked) {
        cameraVM.start(8080);          // MJPEG
        joystickVM.start();            // TCP 8081
        updateNetworkInfo();           // muestra IPs
    } else {
        cameraVM.stop();
        joystickVM.stop();
        binding.cameraIpsLabel.setText("Ver IPs del servidor →");
    }

        });
        binding.connectButton.setOnClickListener(v -> {
            if(streamClientVM.getIsConnected().getValue() == null || !streamClientVM.getIsConnected().getValue()) {
            	String ip = binding.ipEdittext.getText().toString().trim();
                if (ip.matches("^([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\." +
                        "([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\." +
                        "([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\." +
                        "([01]?\\d\\d?|2[0-4]\\d|25[0-5])$")) {
                    streamClientVM.connect("http://" + ip + ":8080");
                } else {
                    Toast.makeText(requireContext(), "IP inválida", Toast.LENGTH_SHORT).show();
                }
            } else {
            	streamClientVM.disconnect();
            }
        });

        btVM.getService().observe(getViewLifecycleOwner(), service -> {
            if (service != null) service.setConnectionListener(this);
        });
        cameraVM.isStreaming().observe(getViewLifecycleOwner(), on -> binding.cameraSwitch.setChecked(on));
    }

    private void showPairedDevices() {
        List<BluetoothDevice> devs = btManager.getPairedDevices();
        if (devs.isEmpty()) {
            Toast.makeText(requireContext(), "No hay dispositivos emparejados", Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> names = new ArrayList<>();
        for (BluetoothDevice d : devs) names.add(btManager.getDeviceDisplayName(d) + "\n" + d.getAddress());
        new AlertDialog.Builder(requireContext())
                .setTitle("Emparejados")
                .setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names),
                        (d, w) -> btVM.getService().getValue().connectToDevice(devs.get(w)))
                .setNegativeButton("Cerrar", null)
                .show();
    }

    private void toggleStreamClient() {
        String ip = binding.ipEdittext.getText().toString().trim();
        if (!ip.matches("^([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\.([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\.([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\.([01]?\\d\\d?|2[0-4]\\d|25[0-5])$")) {
            Toast.makeText(requireContext(), "IP inválida", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!isReceiving) {
            isReceiving = true;
            streamClient.setStreamListener(new StreamClient.StreamListener() {
                @Override public void onFrameReceived(android.graphics.Bitmap frame) { /* ignora */ }
                @Override public void onConnectionEstablished() {
                    if (!isAdded()) return;
                    requireActivity().runOnUiThread(() -> {
                        binding.connectButton.setText("Desconectar");
                        Toast.makeText(requireContext(), "Stream conectado", Toast.LENGTH_SHORT).show();
                    });
                }
                @Override public void onConnectionLost() {
                    if (!isAdded()) return;
                    requireActivity().runOnUiThread(() -> {
                        binding.connectButton.setText("Conectar");
                        Toast.makeText(requireContext(), "Stream perdido", Toast.LENGTH_SHORT).show();
                    });
                }
                @Override public void onError(String e) {
                    if (!isAdded()) return;
                    requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), e, Toast.LENGTH_SHORT).show());
                }
            });
            streamClient.startReceiving("http://" + ip + ":8080");
            binding.connectButton.setText("Desconectar");
        } else {
            streamClient.release();
            isReceiving = false;
            binding.connectButton.setText("Conectar");
        }
    }

    /* ----------  Bluetooth callbacks  ---------- */
    @Override public void onConnectionSuccess(BluetoothDevice d) {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), "BT conectado", Toast.LENGTH_SHORT).show());
    }
    @Override public void onConnectionFailed(BluetoothDevice d, String e) {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), "BT error: " + e, Toast.LENGTH_SHORT).show());
    }
    @Override public void onConnectionLost() {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), "BT perdido", Toast.LENGTH_SHORT).show());
    }
    
    @Override public void onDataReceived(String data) { /* log si quieres */ }
    
    private List<String> getNetworkIps() {
    List<String> list = new ArrayList<>();
    int camPort = 8080;
    int joyPort = 8081;
    try {
        list.add("🌐 Localhost: 127.0.0.1:" + camPort + " (cámara)");
        list.add("🌐 Localhost: 127.0.0.1:" + joyPort + " (joystick)");
        for (java.util.Enumeration<java.net.NetworkInterface> nifs =
             java.net.NetworkInterface.getNetworkInterfaces(); nifs.hasMoreElements(); ) {
            java.net.NetworkInterface nif = nifs.nextElement();
            if (!nif.isUp() || nif.isLoopback()) continue;
            for (java.util.Enumeration<java.net.InetAddress> addrs = nif.getInetAddresses(); addrs.hasMoreElements(); ) {
                java.net.InetAddress addr = addrs.nextElement();
                if (!(addr instanceof java.net.Inet4Address)) continue;
                String ip = addr.getHostAddress();
                String name = nif.getDisplayName().toLowerCase();
                String type;
                if (name.contains("wlan") || name.contains("wifi")) {
                    type = "📶 WiFi";
                } else if (name.contains("ap") || name.contains("ap0")) {
                    type = "📡 Punto de Acceso (AP)";
                } else if (name.contains("eth")) {
                    type = "🔌 Ethernet";
                } else if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                    type = "🏠 Red Local";
                } else {
                    type = "🌍 Internet";
                }
                list.add(type + "  " + ip + ":" + camPort + " (cámara)");
                list.add(type + "  " + ip + ":" + joyPort + " (joystick)");
            }
        }
    } catch (Exception e) {
        list.add("❌ Error obteniendo IPs");
    }
    return list;
}
    
    private void updateNetworkInfo() {
    List<String> ips = getNetworkIps();
    if (ips.isEmpty()) ips.add("No se detectaron interfaces de red");
    new AlertDialog.Builder(requireContext())
            .setTitle("Servidores activos")
            .setAdapter(new ArrayAdapter<>(requireContext(),
                    android.R.layout.simple_list_item_1, ips), null)
            .setPositiveButton("Cerrar", null)
            .show();
}


}