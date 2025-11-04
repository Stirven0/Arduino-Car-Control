package com.aa.arduinocarcontrol.ui.configuracion;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.aa.arduinocarcontrol.R;  // Tu paquete específico
import com.aa.arduinocarcontrol.databinding.FragmetConfiguracionBinding;
public class ConfiguracionFragment extends Fragment {
    
    private FragmetConfiguracionBinding bindig;
    private TextView cameraIpsLabel;
    private TextView bluetoothDevicesLabel;
    private EditText ipEditText;
    private Button connectButton;

    @Override
    public void onDestroy() {
        super.onDestroy();
        bindig = null;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        bindig = FragmetConfiguracionBinding.inflate(inflater, container, false);
        View root = bindig.getRoot();
        initViews(root);
        setupClickListeners();
        return root;
    }

    private void initViews(View view) {
        cameraIpsLabel = bindig.cameraIpsLabel;
        bluetoothDevicesLabel = bindig.bluetoothDevicesLabel;
        ipEditText = bindig.ipEdittext;
        connectButton = bindig.connectButton;
    }

    private void setupClickListeners() {
        // Diálogo para lista de IPs
        cameraIpsLabel.setOnClickListener(v -> showIpsDialog());

        // Diálogo para lista de Bluetooth
        bluetoothDevicesLabel.setOnClickListener(v -> showBluetoothDialog());

        // Botón de conexión manual
        connectButton.setOnClickListener(v -> {
            String ipAddress = ipEditText.getText().toString();
            if (isValidIpAddress(ipAddress)) {
                connectToIp(ipAddress);
            } else {
                Toast.makeText(getContext(), "Dirección IP inválida", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showIpsDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_ips_list, null);
        builder.setView(dialogView);

        ListView ipsListView = dialogView.findViewById(R.id.ips_listview);
        
        // Datos de ejemplo - reemplaza con tus datos reales
        String[] ipsArray = {"192.168.1.100", "192.168.1.101", "192.168.1.102"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(getContext(), 
            android.R.layout.simple_list_item_1, ipsArray);
        ipsListView.setAdapter(adapter);

        AlertDialog dialog = builder.create();
        
        ipsListView.setOnItemClickListener((parent, view, position, id) -> {
            String selectedIp = ipsArray[position];
            copyToClipboard(selectedIp);
            Toast.makeText(getContext(), "IP copiada: " + selectedIp, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        dialog.show();
    }

    private void showBluetoothDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(getContext());
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_bluetooth_list, null);
        builder.setView(dialogView);

        ListView bluetoothListView = dialogView.findViewById(R.id.bluetooth_listview);
        
        // Datos de ejemplo - reemplaza con tus datos reales
        String[] devicesArray = {
            "Dispositivo A - 00:11:22:33:44:55",
            "Dispositivo B - AA:BB:CC:DD:EE:FF",
            "Dispositivo C - 11:22:33:44:55:66"
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(getContext(), 
            android.R.layout.simple_list_item_1, devicesArray);
        bluetoothListView.setAdapter(adapter);

        AlertDialog dialog = builder.create();
        
        bluetoothListView.setOnItemClickListener((parent, view, position, id) -> {
            String selectedDevice = devicesArray[position];
            copyToClipboard(selectedDevice);
            Toast.makeText(getContext(), "Dispositivo copiado", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        dialog.show();
    }

    private void copyToClipboard(String text) {
        ClipboardManager clipboard = (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("Copied text", text);
        clipboard.setPrimaryClip(clip);
    }

    private boolean isValidIpAddress(String ip) {
        String ipPattern = "^([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\." +
                          "([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\." +
                          "([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\." +
                          "([01]?\\d\\d?|2[0-4]\\d|25[0-5])$";
        return ip.matches(ipPattern);
    }

    private void connectToIp(String ipAddress) {
        // Aquí iría tu lógica para conectar con la IP
        Toast.makeText(getContext(), "Conectando a: " + ipAddress, Toast.LENGTH_SHORT).show();
    }
}