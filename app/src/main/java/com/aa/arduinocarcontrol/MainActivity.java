package com.aa.arduinocarcontrol;

import android.os.Bundle;
import android.view.View;
import android.view.Menu;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.navigation.NavigationView;

import androidx.navigation.NavController;
import androidx.navigation.Navigation;
import androidx.navigation.ui.AppBarConfiguration;
import androidx.navigation.ui.NavigationUI;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.appcompat.app.AppCompatActivity;

import com.aa.arduinocarcontrol.databinding.ActivityMainBinding;

public class MainActivity extends AppCompatActivity {

    private AppBarConfiguration mAppBarConfiguration;
    private ActivityMainBinding binding;
    private DrawerLayout drawer;
    private DrawerViewModel drawerViewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setSupportActionBar(binding.appBarMain.toolbar);
        
        drawer = binding.drawerLayout;
        NavigationView navigationView = binding.navView;
        drawerViewModel = new ViewModelProvider(this).get(DrawerViewModel.class);
        
        // Passing each menu ID as a set of Ids because each
        // menu should be considered as top level destinations.
        mAppBarConfiguration = new AppBarConfiguration.Builder(
                R.id.nav_control, R.id.nav_configuracion)
                .setOpenableLayout(drawer)
                .build();
        
        NavController navController = Navigation.findNavController(this, R.id.nav_host_fragment_content_main);
        NavigationUI.setupActionBarWithNavController(this, navController, mAppBarConfiguration);
        NavigationUI.setupWithNavController(navigationView, navController);
        
        setupDrawerListener();
    }
    
    private void setupDrawerListener() {
        drawer.addDrawerListener(new DrawerLayout.DrawerListener() {
            @Override
            public void onDrawerSlide(@NonNull View drawerView, float slideOffset) {
                // Notificar el desplazamiento del drawer
                drawerViewModel.setDrawerSlideOffset(slideOffset);
            }

            @Override
            public void onDrawerOpened(@NonNull View drawerView) {
                // Notificar que el drawer se abrió
                drawerViewModel.setDrawerOpen(true);
            }

            @Override
            public void onDrawerClosed(@NonNull View drawerView) {
                // Notificar que el drawer se cerró
                drawerViewModel.setDrawerOpen(false);
            }

            @Override
            public void onDrawerStateChanged(int newState) {
                // No necesitamos manejar cambios de estado
            }
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.main, menu);
        return true;
    }

    @Override
    public boolean onSupportNavigateUp() {
        NavController navController = Navigation.findNavController(this, R.id.nav_host_fragment_content_main);
        return NavigationUI.navigateUp(navController, mAppBarConfiguration)
                || super.onSupportNavigateUp();
    }
}