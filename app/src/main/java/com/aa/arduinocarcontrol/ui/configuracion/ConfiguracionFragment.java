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
import com.aa.arduinocarcontrol.network.AppPrefs;

import java.util.ArrayList;
import java.util.List;

public class ConfiguracionFragment extends Fragment implements BluetoothConnectionService.ConnectionListener {

    private FragmetConfiguracionBinding binding;
    private BluetoothManager btManager;
    private BluetoothViewModel btVM;
    private CameraStreamingViewModel cameraVM;
    private JoystickTcpViewModel joystickVM;
    private StreamClientViewModel streamClientVM;
    private AppPrefs appPrefs;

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
        joystickVM = act.provideJoystickVM();
        appPrefs = new AppPrefs(requireContext());

        setupModeSelector();
        applyCurrentMode();

        streamClientVM.getIsConnected().observe(getViewLifecycleOwner(), isConnected -> {
            binding.connectButton.setText(isConnected ? "Desconectar" : "Conectar");
            if (isConnected) {
                binding.connectionStatus.setText("Stream remoto conectado");
            } else {
                binding.connectionStatus.setText("");
            }
        });

        binding.bluetoothSwitch.setOnCheckedChangeListener((b, checked) -> {
            if (checked) btManager.enableBluetooth(); else btManager.disableBluetooth();
        });
        binding.bluetoothDevicesLabel.setOnClickListener(v -> showPairedDevices());
        binding.cameraSwitch.setOnCheckedChangeListener((b, checked) -> {
            if (checked) {
                cameraVM.start(8080);
                joystickVM.start();
                updateNetworkInfo();
            } else {
                cameraVM.stop();
                joystickVM.stop();
                binding.cameraIpsLabel.setText("Ver IPs del servidor →");
            }
        });

        binding.connectButton.setOnClickListener(v -> {
            Boolean connected = streamClientVM.getIsConnected().getValue();
            if (connected == null || !connected) {
                String ip = binding.ipEdittext.getText().toString().trim();
                if (ip.matches("^([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\." +
                        "([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\." +
                        "([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\." +
                        "([01]?\\d\\d?|2[0-4]\\d|25[0-5])$")) {
                    appPrefs.setTargetIp(ip);
                    streamClientVM.connect("http://" + ip + ":8080");
                    act.connectTcpClient(ip);
                } else {
                    Toast.makeText(requireContext(), "IP inválida", Toast.LENGTH_SHORT).show();
                }
            } else {
                streamClientVM.disconnect();
                act.disconnectTcpClient();
            }
        });

        btVM.getService().observe(getViewLifecycleOwner(), service -> {
            if (service != null) service.setConnectionListener(this);
        });
        cameraVM.isStreaming().observe(getViewLifecycleOwner(), on -> binding.cameraSwitch.setChecked(on));
    }

    private void setupModeSelector() {
        binding.modeRadioGroup.setOnCheckedChangeListener((group, checkedId) -> {
            String mode;
            if (checkedId == R.id.mode_receptor) {
                mode = AppPrefs.MODE_RECEIVER;
                binding.modeDesc.setText(R.string.mode_receptor_desc);
            } else {
                mode = AppPrefs.MODE_CONTROL;
                binding.modeDesc.setText(R.string.mode_control_desc);
            }
            appPrefs.setMode(mode);
            applyCurrentMode();
            ((MainActivity) requireActivity()).onModeChanged(mode);
        });
    }

    private void applyCurrentMode() {
        boolean isControl = appPrefs.isControlMode();
        binding.modeControl.setChecked(isControl);
        binding.modeReceptor.setChecked(!isControl);

        binding.receiverSection.setVisibility(isControl ? View.GONE : View.VISIBLE);
        binding.controlSection.setVisibility(isControl ? View.VISIBLE : View.GONE);

        binding.modeDesc.setText(isControl ? R.string.mode_control_desc : R.string.mode_receptor_desc);

        if (isControl) {
            String savedIp = appPrefs.getTargetIp();
            if (!savedIp.isEmpty()) {
                binding.ipEdittext.setText(savedIp);
            }
        }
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

    @Override
    public void onConnectionSuccess(BluetoothDevice d) {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), "BT conectado", Toast.LENGTH_SHORT).show());
    }

    @Override
    public void onConnectionFailed(BluetoothDevice d, String e) {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), "BT error: " + e, Toast.LENGTH_SHORT).show());
    }

    @Override
    public void onConnectionLost() {
        if (!isAdded()) return;
        requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), "BT perdido", Toast.LENGTH_SHORT).show());
    }

    @Override
    public void onDataReceived(String data) { }

    private List<String> getNetworkIps() {
        List<String> list = new ArrayList<>();
        int camPort = 8080;
        int joyPort = 8081;
        try {
            list.add("Localhost: 127.0.0.1:" + camPort + " (cámara)");
            list.add("Localhost: 127.0.0.1:" + joyPort + " (joystick)");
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
                        type = "WiFi";
                    } else if (name.contains("ap") || name.contains("ap0")) {
                        type = "Punto de Acceso";
                    } else if (name.contains("eth")) {
                        type = "Ethernet";
                    } else if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                        type = "Red Local";
                    } else {
                        type = "Internet/4G";
                    }
                    list.add(type + "  " + ip + ":" + camPort + " (cámara)");
                    list.add(type + "  " + ip + ":" + joyPort + " (joystick)");
                }
            }
        } catch (Exception e) {
            list.add("Error obteniendo IPs");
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
