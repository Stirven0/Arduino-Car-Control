package com.aa.arduinocarcontrol;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;

import com.aa.arduinocarcontrol.bluetooth.BluetoothConnectionService;
import com.aa.arduinocarcontrol.bluetooth.BluetoothManager;
import com.aa.arduinocarcontrol.databinding.ActivityMainBinding;
import com.aa.arduinocarcontrol.network.AppPrefs;
import com.aa.arduinocarcontrol.network.CommandBridge;
import com.aa.arduinocarcontrol.network.TcpClient;
import com.google.android.material.navigation.NavigationView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private AppBarConfiguration mAppBarConfiguration;
    private ActivityMainBinding binding;

    private BluetoothViewModel bluetoothVM;
    private CameraStreamingViewModel cameraVM;
    private JoystickTcpViewModel joystickVM;
    private StreamClientViewModel streamClientVM;

    private BluetoothManager bluetoothManager;
    private BluetoothConnectionService bluetoothService;

    private AppPrefs appPrefs;
    private TcpClient tcpClient;
    private CommandBridge commandBridge;

    private static final int RC_PERM = 100;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        appPrefs = new AppPrefs(this);

        bluetoothVM = new ViewModelProvider(this).get(BluetoothViewModel.class);
        cameraVM = new ViewModelProvider(this).get(CameraStreamingViewModel.class);
        joystickVM = new ViewModelProvider(this).get(JoystickTcpViewModel.class);
        streamClientVM = new ViewModelProvider(this).get(StreamClientViewModel.class);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.appBarMain.toolbar);

        DrawerLayout drawer = binding.drawerLayout;
        NavigationView navigationView = binding.navView;
        mAppBarConfiguration = new AppBarConfiguration.Builder(
                R.id.nav_control, R.id.nav_configuracion)
                .setOpenableLayout(drawer)
                .build();
        NavController navController = Navigation.findNavController(this, R.id.nav_host_fragment_content_main);
        NavigationUI.setupActionBarWithNavController(this, navController, mAppBarConfiguration);
        NavigationUI.setupWithNavController(navigationView, navController);

        checkPermissions();

        if (appPrefs.isReceiverMode()) {
            initReceiverMode();
        }
    }

    private void initReceiverMode() {
        bluetoothManager = new BluetoothManager(this);
        bluetoothService = new BluetoothConnectionService(bluetoothManager.getBluetoothAdapter());
        bluetoothVM.setService(bluetoothService);

        joystickVM.start();

        commandBridge = new CommandBridge(joystickVM.getServer(), bluetoothVM);
        bluetoothService.setConnectionListener(commandBridge);
    }

    public void onModeChanged(String mode) {
        if (AppPrefs.MODE_RECEIVER.equals(mode)) {
            if (bluetoothManager == null) {
                bluetoothManager = new BluetoothManager(this);
            }
            if (bluetoothService == null) {
                bluetoothService = new BluetoothConnectionService(bluetoothManager.getBluetoothAdapter());
                bluetoothVM.setService(bluetoothService);
            }
            joystickVM.start();

            if (commandBridge == null) {
                commandBridge = new CommandBridge(joystickVM.getServer(), bluetoothVM);
            }
            bluetoothService.setConnectionListener(commandBridge);

            if (tcpClient != null) {
                tcpClient.disconnect();
                tcpClient = null;
            }
        } else {
            joystickVM.stop();
            commandBridge = null;
            if (bluetoothService != null) {
                bluetoothService.disconnect();
            }
        }
    }

    public void connectTcpClient(String ip) {
        if (tcpClient != null) {
            tcpClient.disconnect();
        }
        tcpClient = new TcpClient(ip, 8081);
        tcpClient.setListener(new TcpClient.Listener() {
            @Override
            public void onConnected() {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "TCP conectado", Toast.LENGTH_SHORT).show());
            }

            @Override
            public void onDisconnected() {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "TCP desconectado", Toast.LENGTH_SHORT).show());
            }

            @Override
            public void onCommandReceived(String line) {
            }

            @Override
            public void onError(String error) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "TCP error: " + error, Toast.LENGTH_SHORT).show());
            }
        });
        tcpClient.connect();
    }

    public void disconnectTcpClient() {
        if (tcpClient != null) {
            tcpClient.disconnect();
            tcpClient = null;
        }
    }

    public void sendTcpCommand(String cmd) {
        if (tcpClient != null) {
            tcpClient.send(cmd);
        }
    }

    public TcpClient getTcpClient() {
        return tcpClient;
    }

    @Override
    public boolean onSupportNavigateUp() {
        NavController navController = Navigation.findNavController(this, R.id.nav_host_fragment_content_main);
        return NavigationUI.navigateUp(navController, mAppBarConfiguration) || super.onSupportNavigateUp();
    }

    public BluetoothViewModel provideBluetoothVM() { return bluetoothVM; }
    public CameraStreamingViewModel provideCameraVM() { return cameraVM; }
    public JoystickTcpViewModel provideJoystickVM() { return joystickVM; }
    public StreamClientViewModel provideStreamClientVM() { return streamClientVM; }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (bluetoothManager != null) bluetoothManager.cleanup();
        if (bluetoothService != null) bluetoothService.disconnect();
        joystickVM.stop();
        streamClientVM.disconnect();
        if (tcpClient != null) tcpClient.disconnect();
    }

    private void checkPermissions() {
        List<String> needed = new ArrayList<>();
        needed.add(Manifest.permission.CAMERA);
        needed.add(Manifest.permission.INTERNET);
        needed.add(Manifest.permission.ACCESS_NETWORK_STATE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            needed.add(Manifest.permission.BLUETOOTH_CONNECT);
            needed.add(Manifest.permission.BLUETOOTH_SCAN);
        } else {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION);
        }
        List<String> toAsk = new ArrayList<>();
        for (String p : needed)
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED)
                toAsk.add(p);
        if (!toAsk.isEmpty())
            ActivityCompat.requestPermissions(this, toAsk.toArray(new String[0]), RC_PERM);
    }
}
