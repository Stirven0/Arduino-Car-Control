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
import com.google.android.material.navigation.NavigationView;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private AppBarConfiguration mAppBarConfiguration;
    private ActivityMainBinding binding;

    /*  ViewModels globales  */
    private BluetoothViewModel bluetoothVM;
    private CameraStreamingViewModel cameraVM;
    private JoystickTcpViewModel joystickVM;
    private StreamClientViewModel streamClientVM;


    /*  Bluetooth  */
    private BluetoothManager bluetoothManager;
    private BluetoothConnectionService bluetoothService;

    private static final int RC_PERM = 100;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        /*  Inicializar ViewModels  */
        bluetoothVM = new ViewModelProvider(this).get(BluetoothViewModel.class);
        cameraVM = new ViewModelProvider(this).get(CameraStreamingViewModel.class);
        joystickVM = new ViewModelProvider(this).get(JoystickTcpViewModel.class);
        streamClientVM = new ViewModelProvider(this).get(StreamClientViewModel.class);
        
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.appBarMain.toolbar);

        /*  NavDrawer  */
        DrawerLayout drawer = binding.drawerLayout;
        NavigationView navigationView = binding.navView;
        mAppBarConfiguration = new AppBarConfiguration.Builder(
                R.id.nav_control, R.id.nav_configuracion)
                .setOpenableLayout(drawer)
                .build();
        NavController navController = Navigation.findNavController(this, R.id.nav_host_fragment_content_main);
        NavigationUI.setupActionBarWithNavController(this, navController, mAppBarConfiguration);
        NavigationUI.setupWithNavController(navigationView, navController);

        /*  Permisos  */
        checkPermissions();

        

        /*  Bluetooth  */
        bluetoothManager = new BluetoothManager(this);
        bluetoothService = new BluetoothConnectionService(bluetoothManager.getBluetoothAdapter());
        bluetoothVM.setService(bluetoothService);

        /*  Joystick TCP server  */
        joystickVM.start();

        /*  Streaming camera  */
        // se inicia/desde desde ConfiguracionFragment
    }

    @Override
    public boolean onSupportNavigateUp() {
        NavController navController = Navigation.findNavController(this, R.id.nav_host_fragment_content_main);
        return NavigationUI.navigateUp(navController, mAppBarConfiguration) || super.onSupportNavigateUp();
    }

    /*  ----  expón ViewModels  ----  */
    public BluetoothViewModel provideBluetoothVM() { return bluetoothVM; }
    public CameraStreamingViewModel provideCameraVM() { return cameraVM; }
    public JoystickTcpViewModel provideJoystickVM() { return joystickVM; }
    public StreamClientViewModel provideStreamClientVM() {return streamClientVM;}
    
    /*  ----  limpieza  ----  */
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (bluetoothManager != null) bluetoothManager.cleanup();
        if (bluetoothService != null) bluetoothService.disconnect();
        joystickVM.stop();
        streamClientVM.disconnect();
    }

    /*  ----  permisos  ----  */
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