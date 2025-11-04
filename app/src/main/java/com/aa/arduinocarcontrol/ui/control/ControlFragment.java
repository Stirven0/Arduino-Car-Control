package com.aa.arduinocarcontrol.ui.control;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import androidx.lifecycle.ViewModelProvider;
import com.aa.arduinocarcontrol.DrawerViewModel;
import com.aa.arduinocarcontrol.databinding.FragmentControlBinding;
import com.aa.game_controls.joystick.Joystick;

public class ControlFragment extends Fragment implements Joystick.JoystickListener{

    private FragmentControlBinding bindig;
    private DrawerViewModel drawerViewModel;
    private Joystick Rjoystick;
    private Joystick Ljoystick;
    
    @Override
    public android.view.View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        bindig = FragmentControlBinding.inflate(inflater, container, false);
        View root = bindig.getRoot();
        
        return root;
    }
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        // Inicializar vistas
        initializeViews(view);
        
        // Configurar ViewModel
        setupViewModel();
        
        // Configurar controles
        setupControls();
    }
    
    private void initializeViews(View view) {
        Rjoystick = bindig.Rjoystick;
        Ljoystick = bindig.Ljoystick;
    }
    
    private void setupViewModel() {
        // Obtener el ViewModel compartido con la Activity
        drawerViewModel = new ViewModelProvider(requireActivity()).get(DrawerViewModel.class);
        
        // Observar cambios en el drawer
        observeDrawerState();
    }
    
    
    
    @Override
    public void onDestroy() {
        super.onDestroy();
        // Limpieza
        if (Ljoystick != null) {
            Ljoystick.setJoystickListener(null);
        }
        if(Rjoystick != null) {
        	Rjoystick.setJoystickListener(null);
        }
        if(bindig != null) {
        	bindig = null;
        }
        
    }

    private void observeDrawerState() {
        // Observar desplazamiento del drawer para animación suave
        drawerViewModel.getDrawerSlideOffset().observe(getViewLifecycleOwner(), slideOffset -> {
            if(Rjoystick != null) {
                float controlsAlpha = 1.0f - slideOffset;
                Rjoystick.setAlpha(controlsAlpha);
                
                // Efecto de escala opcional
                float scale = 0.8f + (0.2f * (1.0f - slideOffset));
                Rjoystick.setScaleX(scale);
                Rjoystick.setScaleY(scale);
                }
              if(Ljoystick != null) {
                float controlsAlpha = 1.0f - slideOffset;
                Ljoystick.setAlpha(controlsAlpha);
                
                // Efecto de escala opcional
                float scale = 0.8f + (0.2f * (1.0f - slideOffset));
                Ljoystick.setScaleX(scale);
                Ljoystick.setScaleY(scale);
                }  
        });

        // Observar estado abierto/cerrado del drawer
        drawerViewModel.isDrawerOpen().observe(getViewLifecycleOwner(), isOpen -> {
            if (Rjoystick != null) {
                if (isOpen) {
                    // Ocultar controles cuando el drawer está abierto
                    Rjoystick.setVisibility(View.INVISIBLE);
                } else {
                    // Mostrar controles cuando el drawer está cerrado
                    Rjoystick.setVisibility(View.VISIBLE);
                }
            }
            if (Ljoystick != null) {
                if (isOpen) {
                    // Ocultar controles cuando el drawer está abierto
                    Ljoystick.setVisibility(View.INVISIBLE);
                } else {
                    // Mostrar controles cuando el drawer está cerrado
                    Ljoystick.setVisibility(View.VISIBLE);
                }
            }
        });

        // Observar estado de habilitación de controles
        drawerViewModel.areControlsEnabled().observe(getViewLifecycleOwner(), enabled -> {
            if (Rjoystick != null) {
                Rjoystick.setEnabled(enabled);
            }
            if (Ljoystick != null) {
                Ljoystick.setEnabled(enabled);
            }
        });
    }

    private void setupControls() {
        // Configurar joystick
        if (Ljoystick != null) {
            Ljoystick.setJoystickListener(this);
            //joystick.setMediumJoystick();
        }
        if (Rjoystick != null) {
            Rjoystick.setJoystickListener(this);
            //joystick.setMediumJoystick();
        }
    }

    // Implementación de JoystickListener
    @Override
    public void onJoystickMoved(float xPercent, float yPercent, int id) {
        // Solo procesar movimiento si los controles están habilitados
        Boolean enabled = drawerViewModel.areControlsEnabled().getValue();
//        if (enabled != null && enabled) {
//            
//        }
    }
    
//    @Override
//    public void onResume() {
//        super.onResume();
//        // Ocultar la barra de estado y navegación
//        if (getActivity() != null) {
//            View decorView = getActivity().getWindow().getDecorView();
//            decorView.setSystemUiVisibility(
//                View.SYSTEM_UI_FLAG_FULLSCREEN
//                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
//                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
//            );
//        }
//    }
}
